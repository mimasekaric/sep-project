package com.sep.clientservice.client;

import java.util.List;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.sep.clientservice.common.FieldEncryption;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Encrypts HMAC secrets that are still plain text, once at startup (after Flyway). They come from the dev seed,
 * which keeps readable values so the merchant side knows the secret, and from databases created before
 * encryption. New secrets are encrypted when they are created (AdminService).
 * Safe with several instances: each one only encrypts the same plain value.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PlainSecretEncryptor implements ApplicationRunner {

    private final ClientRepository clients;
    private final FieldEncryption encryption;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        List<Client> plain = clients.findWithPlainHmacSecret();
        plain.forEach(client -> client.setHmacSecretEnc(encryption.encrypt(client.getHmacSecretEnc())));
        if (!plain.isEmpty()) {
            log.info("Encrypted the plain-text HMAC secret of {} client(s)", plain.size());
        }
    }
}
