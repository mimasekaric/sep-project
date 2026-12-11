package com.sep.transactionservice.merchant;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

/**
 * TEMPORARY mock of client-service with the same data as client-db's R__dev_seed.sql.
 * Replace with a real HTTPS client when client-service has its /internal/merchants/verify endpoint.
 * Like client-db, it keeps only the SHA-256 hash of each API key, never the key itself.
 */
@Component
public class MockMerchantClient implements MerchantClient {

    private record Entry(String apiKeyHash, MerchantInfo info) {
    }

    private static final Map<String, Entry> MERCHANTS = Map.of(
        "PARKING-001", new Entry(
            "4b38c333377ab1bc071691e2bef09a1f23a3715c30dff438f0eec1f1d3819b75",
            new MerchantInfo("PARKING-001", "Online Parking", 1L,
                List.of(new PaymentMethodInfo("CARD", Map.of("bankMerchantId", "ACQ-100001")),
                    new PaymentMethodInfo("QR", Map.of("bankMerchantId", "ACQ-100001")),
                    new PaymentMethodInfo("PAYPAL", Map.of()),
                    new PaymentMethodInfo("CRYPTO", Map.of())),
                "https://localhost:4200/payment/success",
                "https://localhost:4200/payment/failed",
                "https://localhost:4200/payment/error")),
        "WEBSHOP-001", new Entry(
            "fc177367593fe1f9011d1529d170e5dba68c0dac35bb2d8a60af0f282a307150",
            new MerchantInfo("WEBSHOP-001", "Demo Web Shop", 2L,
                List.of(new PaymentMethodInfo("CARD", Map.of("bankMerchantId", "ACQ-100002")),
                    new PaymentMethodInfo("PAYPAL", Map.of())),
                "https://webshop.example.com/payment/success",
                "https://webshop.example.com/payment/failed",
                "https://webshop.example.com/payment/error")));

    @Override
    public MerchantInfo verify(String merchantId, String apiKey) {
        Entry entry = merchantId == null ? null : MERCHANTS.get(merchantId);
        if (entry == null || apiKey == null || apiKey.isBlank()) {
            throw new InvalidMerchantCredentialsException();
        }
        byte[] expected = HexFormat.of().parseHex(entry.apiKeyHash());
        byte[] actual = sha256(apiKey);
        // constant-time comparison: the time taken does not reveal how much of the hash matched
        if (!MessageDigest.isEqual(expected, actual)) {
            throw new InvalidMerchantCredentialsException();
        }
        return entry.info();
    }

    private static byte[] sha256(String value) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
    @Override
    public MerchantInfo getMerchant(String merchantId) {
        Entry entry = merchantId == null ? null : MERCHANTS.get(merchantId);
        if (entry == null) {
            // a transaction always belongs to a known merchant, so this is an internal error (500)
            throw new IllegalStateException("Unknown merchant " + merchantId);
        }
        return entry.info();
    }
}
