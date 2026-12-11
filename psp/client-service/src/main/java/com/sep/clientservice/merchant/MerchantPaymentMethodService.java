package com.sep.clientservice.merchant;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sep.clientservice.common.ApiException;
import com.sep.clientservice.common.Audit;
import com.sep.clientservice.merchant.MerchantDtos.MerchantView;
import com.sep.clientservice.merchant.MerchantDtos.MethodState;

import lombok.RequiredArgsConstructor;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

/**
 * Payment methods a merchant is subscribed to.
 * <p>
 * Spec rule: a merchant always has at least one active payment method. Changes take a row lock on the merchant
 * ({@link MerchantRepository#findForUpdate}), so two parallel deactivations cannot both pass the check.
 */
@Service
@RequiredArgsConstructor
public class MerchantPaymentMethodService {

    private final MerchantRepository merchants;
    private final PaymentMethodRepository paymentMethods;
    private final MerchantPaymentMethodRepository merchantMethods;
    private final ObjectMapper objectMapper;

    /** Every payment method of the PSP (also those the merchant never chose), ordered by code. */
    @Transactional(readOnly = true)
    public MerchantView view(Merchant merchant, boolean includeConfig) {
        Map<Long, MerchantPaymentMethod> chosen = merchantMethods.findByIdMerchantId(merchant.getMerchantId()).stream()
                .collect(Collectors.toMap(m -> m.getId().getPaymentMethodId(), Function.identity()));
        List<MethodState> states = paymentMethods.findAllByOrderByCode().stream()
                .map(method -> {
                    MerchantPaymentMethod subscription = chosen.get(method.getId());
                    return subscription == null
                            ? new MethodState(method.getCode(), false, false, null)
                            : new MethodState(method.getCode(), true, subscription.isActive(),
                                    includeConfig ? subscription.getConfigEnc() : null);
                })
                .toList();
        return new MerchantView(merchant.getMerchantId(), merchant.getName(), states);
    }

    /** Subscribes a new merchant to the given methods (all active). */
    @Transactional
    public void subscribe(Merchant merchant, Collection<String> codes) {
        if (codes.isEmpty()) {
            throw ApiException.badRequest("Choose at least one payment method");
        }
        for (String code : codes) {
            PaymentMethod method = method(code);
            MerchantPaymentMethod subscription = new MerchantPaymentMethod();
            subscription.setId(new MerchantPaymentMethodId(merchant.getMerchantId(), method.getId()));
            subscription.setPaymentMethod(method);
            subscription.setActive(true);
            merchantMethods.save(subscription);
        }
    }

    /**
     * Activates (subscribing if needed) or deactivates a payment method of a merchant.
     *
     * @param clientId the client that must own the merchant, or null for the super admin
     */
    @Transactional
    public MerchantView setActive(String merchantId, Long clientId, String code, boolean active, String actor) {
        Merchant merchant = lockOwnedMerchant(merchantId, clientId);
        PaymentMethod method = method(code);
        MerchantPaymentMethodId id = new MerchantPaymentMethodId(merchantId, method.getId());
        MerchantPaymentMethod subscription = merchantMethods.findById(id).orElse(null);

        if (subscription == null) {
            if (!active) {
                return view(merchant, clientId == null);
            }
            subscription = new MerchantPaymentMethod();
            subscription.setId(id);
            subscription.setPaymentMethod(method);
        }
        subscription.setActive(active);
        merchantMethods.saveAndFlush(subscription);

        if (merchantMethods.countByIdMerchantIdAndActiveTrue(merchantId) == 0) {
            Audit.failure("payment-method-change", actor, "last active method",
                    "merchant.id", merchantId, "payment.method", method.getCode());
            // the exception rolls the change back
            throw ApiException.conflict("At least one payment method must stay active");
        }
        Audit.success(active ? "payment-method-activate" : "payment-method-deactivate", actor,
                "merchant.id", merchantId, "payment.method", method.getCode());
        return view(merchant, clientId == null);
    }

    /** Settings of a subscribed method (bank MERCHANT_ID, PayPal account, wallet...): a JSON object. Super admin only. */
    @Transactional
    public MerchantView setConfig(String merchantId, String code, String config, String actor) {
        Merchant merchant = lockOwnedMerchant(merchantId, null);
        PaymentMethod method = method(code);
        MerchantPaymentMethod subscription = merchantMethods
                .findById(new MerchantPaymentMethodId(merchantId, method.getId()))
                .orElseThrow(() -> ApiException.badRequest("The merchant is not subscribed to " + method.getCode()));
        String normalized = config == null || config.isBlank() ? null : requireJsonObject(config);
        subscription.setConfigEnc(normalized);
        Audit.success("payment-method-config", actor, "merchant.id", merchantId, "payment.method", method.getCode());
        return view(merchant, true);
    }

    private Merchant lockOwnedMerchant(String merchantId, Long clientId) {
        Merchant merchant = merchants.findForUpdate(merchantId)
                .orElseThrow(() -> ApiException.notFound("Merchant not found"));
        // a client sees only its own merchants: someone else's merchant looks like a missing one
        if (clientId != null && !merchant.getClient().getId().equals(clientId)) {
            throw ApiException.notFound("Merchant not found");
        }
        return merchant;
    }

    private PaymentMethod method(String code) {
        return paymentMethods.findByCode(code)
                .orElseThrow(() -> ApiException.badRequest("Unknown payment method: " + code));
    }

    private String requireJsonObject(String config) {
        try {
            var node = objectMapper.readTree(config);
            if (node == null || !node.isObject()) {
                throw ApiException.badRequest("The configuration must be a JSON object");
            }
            return objectMapper.writeValueAsString(node);
        } catch (JacksonException e) {
            throw ApiException.badRequest("The configuration is not valid JSON");
        }
    }
}
