package com.sep.clientservice.internal;

import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sep.clientservice.client.Client;
import com.sep.clientservice.common.ApiException;
import com.sep.clientservice.common.Audit;
import com.sep.clientservice.common.FieldEncryption;
import com.sep.clientservice.common.Secrets;
import com.sep.clientservice.internal.InternalDtos.AuthenticateMerchantRequest;
import com.sep.clientservice.internal.InternalDtos.AuthenticatedMerchant;
import com.sep.clientservice.internal.InternalDtos.MerchantDetails;
import com.sep.clientservice.internal.InternalDtos.MethodConfig;
import com.sep.clientservice.merchant.Merchant;
import com.sep.clientservice.merchant.MerchantPaymentMethod;
import com.sep.clientservice.merchant.MerchantPaymentMethodRepository;
import com.sep.clientservice.merchant.MerchantPaymentMethodService;
import com.sep.clientservice.merchant.MerchantRepository;

import lombok.RequiredArgsConstructor;

/** Merchant data for other PSP services (contract "client credentials, active payment methods" in docs/PLAN.md). */
@Service
@RequiredArgsConstructor
public class InternalMerchantService {

    /**
     * Certificate CN of the only service that signs the status webhooks, so the only one that gets the client's
     * HMAC secret (PCI DSS 7: access only for those who need it).
     */
    static final String WEBHOOK_SENDER = "notification-service";

    private final MerchantRepository merchants;
    private final MerchantPaymentMethodRepository merchantMethods;
    private final MerchantPaymentMethodService methodSettings;
    private final FieldEncryption encryption;

    /**
     * Checks MERCHANT_ID + API key of a payment request. The API key belongs to the client, the MERCHANT_ID
     * must be one of that client's merchants. Same answer for every kind of mismatch.
     */
    @Transactional(readOnly = true)
    public AuthenticatedMerchant authenticate(AuthenticateMerchantRequest request, String caller) {
        Merchant merchant = merchants.findByMerchantId(request.merchantId()).orElse(null);
        if (merchant == null || !Secrets.matchesSha256(request.apiKey(), merchant.getClient().getApiKeyHash())) {
            Audit.failure("merchant-authenticate", caller, "invalid merchant id or api key",
                    "merchant.id", request.merchantId());
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid MERCHANT_ID or API key");
        }
        Client client = merchant.getClient();
        List<String> methods = activeMethods(merchant).stream()
                .map(m -> m.getPaymentMethod().getCode())
                .toList();
        return new AuthenticatedMerchant(client.getId(), client.getName(), merchant.getMerchantId(), merchant.getName(),
                methods, client.getSuccessUrl(), client.getFailedUrl(), client.getErrorUrl());
    }

    /**
     * @param caller certificate CN of the calling PSP service; the HMAC secret is decrypted and returned only for
     *               {@link #WEBHOOK_SENDER}, every other caller gets {@code null}
     */
    @Transactional(readOnly = true)
    public MerchantDetails details(String merchantId, String caller) {
        Merchant merchant = merchants.findByMerchantId(merchantId)
                .orElseThrow(() -> ApiException.notFound("Merchant not found"));
        Client client = merchant.getClient();
        Map<Long, Map<String, String>> settings = methodSettings.decryptedSettings(merchantId);
        List<MethodConfig> methods = activeMethods(merchant).stream()
                .map(m -> new MethodConfig(m.getPaymentMethod().getCode(),
                        settings.getOrDefault(m.getPaymentMethod().getId(), Map.of())))
                .toList();
        String hmacSecret = WEBHOOK_SENDER.equals(caller) ? encryption.decrypt(client.getHmacSecretEnc()) : null;
        return new MerchantDetails(client.getId(), client.getName(), merchant.getMerchantId(), merchant.getName(),
                client.getWebhookUrl(), client.getSuccessUrl(), client.getFailedUrl(), client.getErrorUrl(),
                hmacSecret, methods);
    }

    /** Active methods with every required setting filled in; the others cannot process a payment yet. */
    private List<MerchantPaymentMethod> activeMethods(Merchant merchant) {
        Set<Long> incomplete = methodSettings.incompleteMethodIds(merchant.getMerchantId());
        return merchantMethods.findByIdMerchantIdAndActiveTrue(merchant.getMerchantId()).stream()
                .filter(m -> !incomplete.contains(m.getPaymentMethod().getId()))
                .sorted((a, b) -> a.getPaymentMethod().getCode().compareTo(b.getPaymentMethod().getCode()))
                .toList();
    }
}
