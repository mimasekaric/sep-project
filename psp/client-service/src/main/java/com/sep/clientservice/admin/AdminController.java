package com.sep.clientservice.admin;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.sep.clientservice.admin.AdminDtos.AddFieldRequest;
import com.sep.clientservice.admin.AdminDtos.AddMerchantRequest;
import com.sep.clientservice.admin.AdminDtos.AddPaymentMethodRequest;
import com.sep.clientservice.admin.AdminDtos.ApiKeyResponse;
import com.sep.clientservice.admin.AdminDtos.ClientDetail;
import com.sep.clientservice.admin.AdminDtos.ClientSummary;
import com.sep.clientservice.admin.AdminDtos.PaymentMethodView;
import com.sep.clientservice.admin.AdminDtos.RegisterClientRequest;
import com.sep.clientservice.admin.AdminDtos.RegisterClientResponse;
import com.sep.clientservice.admin.AdminDtos.SetMethodActiveRequest;
import com.sep.clientservice.admin.AdminDtos.TemporaryPasswordResponse;
import com.sep.clientservice.merchant.MerchantDtos.MerchantView;
import com.sep.clientservice.merchant.MerchantDtos.SetMethodConfigRequest;
import com.sep.clientservice.merchant.MerchantPaymentMethodService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/** Administrator portal of the PSP Dashboard. Only {@code ROLE_SUPER_ADMIN} (see SecurityConfig). */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {

    private final AdminService adminService;
    private final MerchantPaymentMethodService merchantMethods;

    @GetMapping("/clients")
    public List<ClientSummary> clients() {
        return adminService.listClients();
    }

    @PostMapping("/clients")
    @ResponseStatus(HttpStatus.CREATED)
    public RegisterClientResponse registerClient(@AuthenticationPrincipal Jwt jwt,
                                                 @Valid @RequestBody RegisterClientRequest request) {
        return adminService.registerClient(request, jwt.getSubject());
    }

    @GetMapping("/clients/{clientId}")
    public ClientDetail client(@PathVariable Long clientId) {
        return adminService.getClient(clientId);
    }

    @PostMapping("/clients/{clientId}/merchants")
    @ResponseStatus(HttpStatus.CREATED)
    public MerchantView addMerchant(@AuthenticationPrincipal Jwt jwt, @PathVariable Long clientId,
                                    @Valid @RequestBody AddMerchantRequest request) {
        return adminService.addMerchant(clientId, request, jwt.getSubject());
    }

    @PostMapping("/clients/{clientId}/api-key")
    public ApiKeyResponse rotateApiKey(@AuthenticationPrincipal Jwt jwt, @PathVariable Long clientId) {
        return adminService.rotateApiKey(clientId, jwt.getSubject());
    }

    @PostMapping("/users/{userId}/reset-password")
    public TemporaryPasswordResponse resetPassword(@AuthenticationPrincipal Jwt jwt, @PathVariable Long userId) {
        return adminService.resetPassword(userId, jwt.getSubject());
    }

    @PostMapping("/users/{userId}/reset-mfa")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resetMfa(@AuthenticationPrincipal Jwt jwt, @PathVariable Long userId) {
        adminService.resetMfa(userId, jwt.getSubject());
    }

    @PutMapping("/merchants/{merchantId}/payment-methods/{code}")
    public MerchantView setMethodActive(@AuthenticationPrincipal Jwt jwt, @PathVariable String merchantId,
                                        @PathVariable String code, @Valid @RequestBody SetMethodActiveRequest request) {
        return merchantMethods.setActive(merchantId, null, code, request.active(), jwt.getSubject());
    }

    @PutMapping("/merchants/{merchantId}/payment-methods/{code}/config")
    public MerchantView setMethodConfig(@AuthenticationPrincipal Jwt jwt, @PathVariable String merchantId,
                                        @PathVariable String code, @Valid @RequestBody SetMethodConfigRequest request) {
        return merchantMethods.setConfig(merchantId, null, code, request.values(), jwt.getSubject());
    }

    @GetMapping("/payment-methods")
    public List<PaymentMethodView> paymentMethods() {
        return adminService.listPaymentMethods();
    }

    @PostMapping("/payment-methods")
    @ResponseStatus(HttpStatus.CREATED)
    public PaymentMethodView addPaymentMethod(@AuthenticationPrincipal Jwt jwt,
                                              @Valid @RequestBody AddPaymentMethodRequest request) {
        return adminService.addPaymentMethod(request, jwt.getSubject());
    }

    @PostMapping("/payment-methods/{code}/fields")
    @ResponseStatus(HttpStatus.CREATED)
    public PaymentMethodView addField(@AuthenticationPrincipal Jwt jwt, @PathVariable String code,
                                      @Valid @RequestBody AddFieldRequest request) {
        return adminService.addField(code, request, jwt.getSubject());
    }

    @DeleteMapping("/payment-methods/{code}/fields/{fieldId}")
    public PaymentMethodView removeField(@AuthenticationPrincipal Jwt jwt, @PathVariable String code,
                                         @PathVariable Long fieldId) {
        return adminService.removeField(code, fieldId, jwt.getSubject());
    }
}
