package com.sep.clientservice.admin;

import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sep.clientservice.admin.AdminDtos.AddFieldRequest;
import com.sep.clientservice.admin.AdminDtos.AddMerchantRequest;
import com.sep.clientservice.admin.AdminDtos.AddPaymentMethodRequest;
import com.sep.clientservice.admin.AdminDtos.ApiKeyResponse;
import com.sep.clientservice.admin.AdminDtos.ClientDetail;
import com.sep.clientservice.admin.AdminDtos.ClientSummary;
import com.sep.clientservice.admin.AdminDtos.FieldDefinition;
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
import com.sep.clientservice.merchant.MerchantMethodConfigRepository;
import com.sep.clientservice.merchant.MerchantDtos.MerchantView;
import com.sep.clientservice.merchant.MerchantPaymentMethodService;
import com.sep.clientservice.merchant.MerchantRepository;
import com.sep.clientservice.merchant.PaymentMethod;
import com.sep.clientservice.merchant.PaymentMethodField;
import com.sep.clientservice.merchant.PaymentMethodFieldRepository;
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
    private final PaymentMethodFieldRepository fields;
    private final MerchantMethodConfigRepository configs;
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
                .map(merchant -> merchantMethods.view(merchant))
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
        return merchantMethods.view(merchant);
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
                .map(this::methodView)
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
        return methodView(method);
    }

    /**
     * New setting of a payment method; every merchant of the method can fill it in at once.
     * A new required field makes the method "incomplete" for merchants until they fill it in.
     */
    @Transactional
    public PaymentMethodView addField(String code, AddFieldRequest request, String admin) {
        PaymentMethod method = paymentMethod(code);
        if (fields.existsByPaymentMethodIdAndFieldKey(method.getId(), request.key())) {
            throw ApiException.conflict("The payment method already has the setting " + request.key());
        }
        PaymentMethodField field = new PaymentMethodField();
        field.setPaymentMethod(method);
        field.setFieldKey(request.key());
        field.setLabel(request.label().trim());
        field.setRequired(request.isRequired());
        field.setSecret(request.isSecret());
        fields.save(field);
        Audit.success("payment-method-field-add", admin, "payment.method", method.getCode(), "field", field.getFieldKey());
        return methodView(method);
    }

    /**
     * Removes a setting of a payment method together with the values merchants entered for it.
     * Locked settings (read by the plug-in code, e.g. CARD bankMerchantId) cannot be removed.
     */
    @Transactional
    public PaymentMethodView removeField(String code, Long fieldId, String admin) {
        PaymentMethod method = paymentMethod(code);
        PaymentMethodField field = fields.findByIdAndPaymentMethodId(fieldId, method.getId())
                .orElseThrow(() -> ApiException.notFound("Setting not found"));
        if (field.isLocked()) {
            Audit.failure("payment-method-field-remove", admin, "locked field",
                    "payment.method", method.getCode(), "field", field.getFieldKey());
            throw ApiException.conflict(field.getLabel() + " is used by the " + method.getCode()
                    + " plug-in and cannot be removed");
        }
        configs.deleteByFieldId(field.getId());
        fields.delete(field);
        fields.flush();
        Audit.success("payment-method-field-remove", admin, "payment.method", method.getCode(), "field", field.getFieldKey());
        return methodView(method);
    }

    private PaymentMethodView methodView(PaymentMethod method) {
        List<FieldDefinition> definitions = fields.findByPaymentMethodIdOrderById(method.getId()).stream()
                .map(f -> new FieldDefinition(f.getId(), f.getFieldKey(), f.getLabel(), f.isRequired(), f.isSecret(),
                        f.isLocked()))
                .toList();
        return new PaymentMethodView(method.getId(), method.getCode(), definitions);
    }

    private PaymentMethod paymentMethod(String code) {
        return paymentMethods.findByCode(code)
                .orElseThrow(() -> ApiException.notFound("Payment method not found"));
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
