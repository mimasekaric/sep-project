package com.sep.clientservice.merchant;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sep.clientservice.common.ApiException;
import com.sep.clientservice.common.Audit;
import com.sep.clientservice.common.FieldEncryption;
import com.sep.clientservice.merchant.MerchantDtos.FieldState;
import com.sep.clientservice.merchant.MerchantDtos.MerchantView;
import com.sep.clientservice.merchant.MerchantDtos.MethodState;

import lombok.RequiredArgsConstructor;

/**
 * Payment methods a merchant is subscribed to, and their settings.
 * <p>
 * Spec rule: a merchant always has at least one active payment method. Changes take a row lock on the merchant
 * ({@link MerchantRepository#findForUpdate}), so two parallel deactivations cannot both pass the check.
 * <p>
 * Settings: every method defines its fields ({@link PaymentMethodField}); a merchant has one value per field
 * ({@link MerchantMethodConfig}). Values of secret fields are stored encrypted and never returned to the browser.
 */
@Service
@RequiredArgsConstructor
public class MerchantPaymentMethodService {

    private final MerchantRepository merchants;
    private final PaymentMethodRepository paymentMethods;
    private final MerchantPaymentMethodRepository merchantMethods;
    private final PaymentMethodFieldRepository fields;
    private final MerchantMethodConfigRepository configs;
    private final FieldEncryption encryption;

    /** Every payment method of the PSP (also those the merchant never chose), ordered by code. */
    @Transactional(readOnly = true)
    public MerchantView view(Merchant merchant) {
        Map<Long, MerchantPaymentMethod> chosen = merchantMethods.findByIdMerchantId(merchant.getMerchantId()).stream()
                .collect(Collectors.toMap(m -> m.getId().getPaymentMethodId(), Function.identity()));
        Map<Long, List<PaymentMethodField>> fieldsByMethod = fields.findAllByOrderById().stream()
                .collect(Collectors.groupingBy(f -> f.getPaymentMethod().getId()));
        List<MerchantMethodConfig> merchantConfigs = configs.findByIdMerchantId(merchant.getMerchantId());
        Set<Long> filled = merchantConfigs.stream()
                .map(c -> c.getId().getFieldId())
                .collect(Collectors.toSet());
        // secret values never leave the service
        Map<Long, String> plainValues = merchantConfigs.stream()
                .filter(c -> !c.getField().isSecret())
                .collect(Collectors.toMap(c -> c.getId().getFieldId(), MerchantMethodConfig::getFieldValue));

        List<MethodState> states = paymentMethods.findAllByOrderByCode().stream()
                .map(method -> {
                    List<FieldState> fieldStates = fieldsByMethod.getOrDefault(method.getId(), List.of()).stream()
                            .map(f -> new FieldState(f.getFieldKey(), f.getLabel(), f.isRequired(), f.isSecret(),
                                    plainValues.get(f.getId()), filled.contains(f.getId())))
                            .toList();
                    boolean configured = fieldStates.stream().noneMatch(f -> f.required() && !f.hasValue());
                    MerchantPaymentMethod subscription = chosen.get(method.getId());
                    return subscription == null
                            ? new MethodState(method.getCode(), false, false, configured, fieldStates)
                            : new MethodState(method.getCode(), true, subscription.isActive(), configured, fieldStates);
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
                return view(merchant);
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
        return view(merchant);
    }

    /**
     * Saves the settings of a subscribed method (bank MERCHANT_ID, PayPal account, wallet...).
     * Every required field must end up with a value; otherwise nothing is saved.
     *
     * @param clientId the client that must own the merchant, or null for the super admin
     */
    @Transactional
    public MerchantView setConfig(String merchantId, Long clientId, String code, Map<String, String> values,
                                  String actor) {
        Merchant merchant = lockOwnedMerchant(merchantId, clientId);
        PaymentMethod method = method(code);
        if (!merchantMethods.existsById(new MerchantPaymentMethodId(merchantId, method.getId()))) {
            throw ApiException.badRequest("The merchant is not subscribed to " + method.getCode());
        }
        List<PaymentMethodField> methodFields = fields.findByPaymentMethodIdOrderById(method.getId());
        Set<String> unknown = new HashSet<>(values.keySet());
        methodFields.forEach(f -> unknown.remove(f.getFieldKey()));
        if (!unknown.isEmpty()) {
            throw ApiException.badRequest("Unknown setting of " + method.getCode() + ": " + String.join(", ", unknown));
        }

        Map<Long, MerchantMethodConfig> stored = configs.findByIdMerchantId(merchantId).stream()
                .collect(Collectors.toMap(c -> c.getId().getFieldId(), Function.identity()));
        List<String> missing = new ArrayList<>();
        for (PaymentMethodField field : methodFields) {
            String value = values.get(field.getFieldKey());
            value = value == null ? "" : value.strip();
            MerchantMethodConfig current = stored.get(field.getId());

            if (value.isEmpty()) {
                // a secret is never sent to the browser, so an empty secret field means "keep it"
                if (current != null && !field.isSecret()) {
                    configs.delete(current);
                    current = null;
                }
            } else {
                if (value.length() > MerchantDtos.MAX_VALUE_LENGTH) {
                    throw ApiException.badRequest(field.getLabel() + ": at most "
                            + MerchantDtos.MAX_VALUE_LENGTH + " characters");
                }
                if (current == null) {
                    current = new MerchantMethodConfig();
                    current.setId(new MerchantMethodConfigId(merchantId, field.getId()));
                    current.setField(field);
                    current.setPaymentMethodId(method.getId());
                }
                current.setFieldValue(field.isSecret() ? encryption.encrypt(value) : value);
                configs.save(current);
            }
            if (field.isRequired() && current == null) {
                missing.add(field.getLabel());
            }
        }
        if (!missing.isEmpty()) {
            // the exception rolls back everything saved above
            throw ApiException.badRequest("Required: " + String.join(", ", missing));
        }
        configs.flush();
        Audit.success("payment-method-config", actor, "merchant.id", merchantId, "payment.method", method.getCode());
        return view(merchant);
    }

    /** Settings of a merchant's method as {key: value}, secrets decrypted. For the internal API (plug-ins) only. */
    @Transactional(readOnly = true)
    public Map<Long, Map<String, String>> decryptedSettings(String merchantId) {
        Map<Long, Map<String, String>> byMethod = new LinkedHashMap<>();
        for (MerchantMethodConfig config : configs.findByIdMerchantId(merchantId)) {
            PaymentMethodField field = config.getField();
            String value = field.isSecret() ? encryption.decrypt(config.getFieldValue()) : config.getFieldValue();
            byMethod.computeIfAbsent(config.getPaymentMethodId(), id -> new LinkedHashMap<>())
                    .put(field.getFieldKey(), value);
        }
        return byMethod;
    }

    /** Methods with a required setting the merchant has not filled in yet: a payment with them cannot work. */
    @Transactional(readOnly = true)
    public Set<Long> incompleteMethodIds(String merchantId) {
        Set<Long> filled = configs.findByIdMerchantId(merchantId).stream()
                .map(c -> c.getId().getFieldId())
                .collect(Collectors.toSet());
        return fields.findAllByOrderById().stream()
                .filter(f -> f.isRequired() && !filled.contains(f.getId()))
                .map(f -> f.getPaymentMethod().getId())
                .collect(Collectors.toSet());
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
}
