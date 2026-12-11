package com.sep.clientservice.admin;

import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sep.clientservice.admin.AdminDtos.AddMerchantRequest;
import com.sep.clientservice.admin.AdminDtos.AddPaymentMethodRequest;
import com.sep.clientservice.admin.AdminDtos.ApiKeyResponse;
import com.sep.clientservice.admin.AdminDtos.ClientDetail;
import com.sep.clientservice.admin.AdminDtos.ClientSummary;
import com.sep.clientservice.admin.AdminDtos.PaymentMethodView;
import com.sep.clientservice.admin.AdminDtos.RegisterClientRequest;
import com.sep.clientservice.admin.AdminDtos.RegisterClientResponse;
import com.sep.clientservice.admin.AdminDtos.TemporaryPasswordResponse;
import com.sep.clientservice.admin.AdminDtos.UserView;
import com.sep.clientservice.client.Client;
import com.sep.clientservice.client.ClientRepository;
import com.sep.clientservice.common.ApiException;
import com.sep.clientservice.common.Audit;
import com.sep.clientservice.common.FieldEncryption;
import com.sep.clientservice.common.Secrets;
import com.sep.clientservice.merchant.Merchant;
import com.sep.clientservice.merchant.MerchantDtos.MerchantView;
import com.sep.clientservice.merchant.MerchantPaymentMethodService;
import com.sep.clientservice.merchant.MerchantRepository;
import com.sep.clientservice.merchant.PaymentMethod;
import com.sep.clientservice.merchant.PaymentMethodRepository;
import com.sep.clientservice.user.PspRole;
import com.sep.clientservice.user.PspUser;
import com.sep.clientservice.user.PspUserRepository;

import lombok.RequiredArgsConstructor;

/**
 * Super admin functions: registration of clients (spec: "Registraciju novih klijenata obavlja super admin"),
 * their merchants, credentials and the list of payment methods (plug-ins) of the PSP.
 * Changes take effect immediately, without restarting the PSP (spec: high availability).
 */
@Service
@RequiredArgsConstructor
public class AdminService {

    private final ClientRepository clients;
    private final MerchantRepository merchants;
    private final PspUserRepository users;
    private final PaymentMethodRepository paymentMethods;
    private final MerchantPaymentMethodService merchantMethods;
    private final PasswordEncoder passwordEncoder;
    private final FieldEncryption encryption;

    @Transactional
    public RegisterClientResponse registerClient(RegisterClientRequest request, String admin) {
        String name = request.name().trim();
        if (clients.existsByNameIgnoreCase(name)) {
            throw ApiException.conflict("A client with this name already exists");
        }
        if (users.existsByUsername(request.adminUsername())) {
            throw ApiException.conflict("The username is already taken");
        }

        String apiKey = Secrets.newApiKey();
        String hmacSecret = Secrets.newHmacSecret();
        Client client = new Client();
        client.setName(name);
        client.setApiKeyHash(Secrets.sha256Hex(apiKey));
        // Needed in clear text to sign the webhooks, so it is encrypted instead of hashed (PCI DSS 3.5)
        client.setHmacSecretEnc(encryption.encrypt(hmacSecret));
        client.setWebhookUrl(request.webhookUrl());
        client.setSuccessUrl(request.successUrl());
        client.setFailedUrl(request.failedUrl());
        client.setErrorUrl(request.errorUrl());
        clients.save(client);

        String merchantName = request.merchantName() == null || request.merchantName().isBlank()
                ? name : request.merchantName().trim();
        Merchant merchant = createMerchant(client, merchantName, request.paymentMethods());

        String temporaryPassword = Secrets.newTemporaryPassword();
        PspUser user = new PspUser();
        user.setClient(client);
        user.setUsername(request.adminUsername());
        user.setPasswordHash(passwordEncoder.encode(temporaryPassword));
        user.setRole(PspRole.CLIENT);
        user.setMustChangePassword(true);
        users.save(user);

        Audit.success("client-register", admin, "client.id", client.getId(), "client.name", name,
                "merchant.id", merchant.getMerchantId(), "user.target.name", user.getUsername());
        return new RegisterClientResponse(client.getId(), merchant.getMerchantId(), apiKey, hmacSecret,
                user.getUsername(), temporaryPassword);
    }

    @Transactional(readOnly = true)
    public List<ClientSummary> listClients() {
        return clients.findAllByOrderByName().stream()
                .map(client -> new ClientSummary(
                        client.getId(),
                        client.getName(),
                        merchants.findByClientIdOrderByName(client.getId()).stream().map(Merchant::getMerchantId).toList(),
                        users.findByClientIdOrderByUsername(client.getId()).stream().map(PspUser::getUsername).toList()))
                .toList();
    }

    @Transactional(readOnly = true)
    public ClientDetail getClient(Long clientId) {
        Client client = client(clientId);
        Instant now = Instant.now();
        List<MerchantView> merchantViews = merchants.findByClientIdOrderByName(clientId).stream()
                .map(merchant -> merchantMethods.view(merchant, true))
                .toList();
        List<UserView> userViews = users.findByClientIdOrderByUsername(clientId).stream()
                .map(user -> new UserView(user.getId(), user.getUsername(), user.isMustChangePassword(), user.isMfaEnabled(),
                        user.getLockedUntil() != null && user.getLockedUntil().isAfter(now), user.getLockedUntil()))
                .toList();
        return new ClientDetail(client.getId(), client.getName(), client.getWebhookUrl(), client.getSuccessUrl(),
                client.getFailedUrl(), client.getErrorUrl(), merchantViews, userViews);
    }

    /** A client can serve several merchants (spec: from a single web shop to systems with many merchants). */
    @Transactional
    public MerchantView addMerchant(Long clientId, AddMerchantRequest request, String admin) {
        Merchant merchant = createMerchant(client(clientId), request.name().trim(), request.paymentMethods());
        Audit.success("merchant-add", admin, "client.id", clientId, "merchant.id", merchant.getMerchantId());
        return merchantMethods.view(merchant, true);
    }

    /** Replaces the API key of a client (lost or leaked key); the old one stops working at once. */
    @Transactional
    public ApiKeyResponse rotateApiKey(Long clientId, String admin) {
        Client client = client(clientId);
        String apiKey = Secrets.newApiKey();
        client.setApiKeyHash(Secrets.sha256Hex(apiKey));
        Audit.success("api-key-rotate", admin, "client.id", clientId);
        return new ApiKeyResponse(clientId, apiKey);
    }

    /** New temporary password, to be changed at the next login; also unlocks the account. */
    @Transactional
    public TemporaryPasswordResponse resetPassword(Long userId, String admin) {
        PspUser user = users.findById(userId)
                .filter(u -> u.getRole() == PspRole.CLIENT)
                .orElseThrow(() -> ApiException.notFound("User not found"));
        String temporaryPassword = Secrets.newTemporaryPassword();
        user.setPasswordHash(passwordEncoder.encode(temporaryPassword));
        user.setMustChangePassword(true);
        user.setFailedLoginAttempts(0);
        user.setLockedUntil(null);
        Audit.success("password-reset", admin, "user.target.name", user.getUsername());
        return new TemporaryPasswordResponse(user.getUsername(), temporaryPassword);
    }

    /**
     * Lost or replaced phone: removes the paired Authenticator app; the user pairs a new one at the next login.
     * The password stays the same.
     */
    @Transactional
    public void resetMfa(Long userId, String admin) {
        PspUser user = users.findById(userId)
                .filter(u -> u.getRole() == PspRole.CLIENT)
                .orElseThrow(() -> ApiException.notFound("User not found"));
        user.setMfaEnabled(false);
        user.setMfaSecretEnc(null);
        user.setMfaLastStep(null);
        Audit.success("mfa-reset", admin, "user.target.name", user.getUsername());
    }

    @Transactional(readOnly = true)
    public List<PaymentMethodView> listPaymentMethods() {
        return paymentMethods.findAllByOrderByCode().stream()
                .map(method -> new PaymentMethodView(method.getId(), method.getCode()))
                .toList();
    }

    /** Registers the code of a new plug-in; merchants can choose it right away, without restarting the PSP. */
    @Transactional
    public PaymentMethodView addPaymentMethod(AddPaymentMethodRequest request, String admin) {
        if (paymentMethods.existsByCode(request.code())) {
            throw ApiException.conflict("The payment method already exists");
        }
        PaymentMethod method = new PaymentMethod();
        method.setCode(request.code());
        paymentMethods.save(method);
        Audit.success("payment-method-add", admin, "payment.method", method.getCode());
        return new PaymentMethodView(method.getId(), method.getCode());
    }

    private Merchant createMerchant(Client client, String name, List<String> codes) {
        Merchant merchant = new Merchant();
        merchant.setClient(client);
        merchant.setName(name);
        merchant.setMerchantId(uniqueMerchantId());
        merchants.save(merchant);
        Set<String> uniqueCodes = new LinkedHashSet<>(codes);
        merchantMethods.subscribe(merchant, uniqueCodes);
        return merchant;
    }

    private String uniqueMerchantId() {
        for (int attempt = 0; attempt < 5; attempt++) {
            String merchantId = Secrets.newMerchantId();
            if (!merchants.existsByMerchantId(merchantId)) {
                return merchantId;
            }
        }
        throw new IllegalStateException("Could not generate a unique MERCHANT_ID");
    }

    private Client client(Long clientId) {
        return clients.findById(clientId).orElseThrow(() -> ApiException.notFound("Client not found"));
    }
}
