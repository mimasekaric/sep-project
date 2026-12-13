package com.sep.bankservice.mobile;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * API of the mobile banking app (bank-frontend /mobile). Everything except login needs the login token
 * (MobileSecurityConfig); the customer is always the logged-in one, never an id sent by the app.
 */
@RestController
public class MobileController {

    private final MobileAuthService authService;
    private final MobileQrService qrService;

    public MobileController(MobileAuthService authService, MobileQrService qrService) {
        this.authService = authService;
        this.qrService = qrService;
    }

    public record LoginRequest(@NotBlank @Size(max = 100) String username, @NotBlank @Size(max = 100) String password) {
        @Override
        public String toString() {
            return "LoginRequest[username=" + username + ", password hidden]";
        }
    }

    public record QrRequest(@NotBlank @Size(max = 500) String qrText) {
    }

    public record AccountResponse(String accountNumber, BigDecimal balance, String currency) {
    }

    @PostMapping("/api/mobile/login")
    public MobileAuthService.LoginResult login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request.username().trim(), request.password());
    }

    @PostMapping("/api/mobile/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@RequestHeader("Authorization") String authorization) {
        authService.logout(authorization.substring("Bearer ".length()));
    }

    @GetMapping("/api/mobile/accounts")
    public List<AccountResponse> accounts(@AuthenticationPrincipal Long customerId) {
        return qrService.accountsOf(customerId).stream()
            .map(a -> new AccountResponse(a.getAccountNumber(), a.getBalance(), a.getCurrency()))
            .toList();
    }

    /** Step 1 in the app: show what the scanned code would pay (nothing is paid yet). */
    @PostMapping("/api/mobile/qr/preview")
    public MobileQrService.QrPreview preview(@AuthenticationPrincipal Long customerId,
                                             @Valid @RequestBody QrRequest request) {
        return qrService.preview(customerId, request.qrText().trim());
    }

    /** Step 2 in the app: the customer confirms and pays. */
    @PostMapping("/api/mobile/qr/pay")
    public MobileQrService.QrPayResult pay(@AuthenticationPrincipal Long customerId,
                                           @Valid @RequestBody QrRequest request) {
        return qrService.pay(customerId, request.qrText().trim());
    }
}
