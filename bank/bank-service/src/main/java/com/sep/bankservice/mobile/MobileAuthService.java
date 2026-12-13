package com.sep.bankservice.mobile;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sep.bankservice.customer.BankCustomer;
import com.sep.bankservice.customer.BankCustomerRepository;
import com.sep.bankservice.payment.BankException;

/**
 * Login of the mobile banking app. The password is checked against the BCrypt hash in bank_customer; on success the
 * app gets a random token (like a session id) that is valid for 30 minutes. Logins are audited (PCI DSS 10).
 */
@Service
public class MobileAuthService {

    private static final Logger audit = LoggerFactory.getLogger("AUDIT");
    static final Duration SESSION_TIME = Duration.ofMinutes(30);

    private final BankCustomerRepository customers;
    private final MobileSessionRepository sessions;
    private final BCryptPasswordEncoder bcrypt = new BCryptPasswordEncoder();
    private final SecureRandom random = new SecureRandom();

    public MobileAuthService(BankCustomerRepository customers, MobileSessionRepository sessions) {
        this.customers = customers;
        this.sessions = sessions;
    }

    public record LoginResult(String token, String name, Instant expiresAt) {
    }

    @Transactional
    public LoginResult login(String username, String password) {
        Optional<BankCustomer> found = customers.findByUsername(username);
        // the same answer for an unknown user and a wrong password, so usernames cannot be guessed
        if (found.isEmpty() || !bcrypt.matches(password, found.get().getPasswordHash())) {
            audit.warn("event.action=mobile-login event.outcome=failure user.name={}", username);
            throw BankException.invalidLogin();
        }
        BankCustomer customer = found.get();
        sessions.deleteExpired(Instant.now());

        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

        MobileSession session = new MobileSession();
        session.setTokenHash(hash(token));
        session.setCustomerId(customer.getId());
        session.setExpiresAt(Instant.now().plus(SESSION_TIME));
        sessions.save(session);

        audit.info("event.action=mobile-login event.outcome=success user.id={}", customer.getId());
        return new LoginResult(token, customer.getName(), session.getExpiresAt());
    }

    @Transactional
    public void logout(String token) {
        sessions.deleteById(hash(token));
    }

    /** The customer a token belongs to, or empty if the token is unknown or expired. */
    @Transactional(readOnly = true)
    public Optional<Long> customerOf(String token) {
        return sessions.findById(hash(token))
            .filter(s -> s.getExpiresAt().isAfter(Instant.now()))
            .map(MobileSession::getCustomerId);
    }

    static String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}
