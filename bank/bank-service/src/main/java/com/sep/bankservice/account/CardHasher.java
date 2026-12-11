package com.sep.bankservice.account;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.HexFormat;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Keyed hash of the card number: lowercase hex HMAC-SHA256(PAN, PAN_HMAC_KEY), exactly as db/seed computes it.
 * The bank stores only this hash, never the PAN (PCI DSS 3). Without the key the hash cannot be recomputed. brojeva kartica ima relativno malo, pa bi napadač mogao izračunati heš svakog mogućeg broja i uporediti. HMAC traži i tajni ključ (PAN_HMAC_KEY iz .env), a bez njega se heš ne može ponoviti.
 */
@Component
public class CardHasher {

    private final SecretKeySpec key;

    public CardHasher(@Value("${bank.pan-hmac-key}") String panHmacKey) {
        this.key = new SecretKeySpec(panHmacKey.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }

    public String hashPan(String pan) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(key);
            return HexFormat.of().formatHex(mac.doFinal(pan.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HmacSHA256 not available", e);
        }
    }
}
