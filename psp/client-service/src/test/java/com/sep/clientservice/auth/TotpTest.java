package com.sep.clientservice.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.OptionalLong;

import org.junit.jupiter.api.Test;

class TotpTest {

    /** RFC 6238 Appendix B, SHA-1 key "12345678901234567890". */
    private static final byte[] RFC_KEY = "12345678901234567890".getBytes(StandardCharsets.US_ASCII);

    @Test
    void matchesRfc6238TestVectors() {
        assertThat(Totp.code(RFC_KEY, 59L / 30, 8)).isEqualTo("94287082");
        assertThat(Totp.code(RFC_KEY, 1111111109L / 30, 8)).isEqualTo("07081804");
        assertThat(Totp.code(RFC_KEY, 1234567890L / 30, 8)).isEqualTo("89005924");
        assertThat(Totp.code(RFC_KEY, 20000000000L / 30, 8)).isEqualTo("65353130");
    }

    @Test
    void base32RoundTrip() {
        String secret = Totp.base32Encode(RFC_KEY);
        assertThat(secret).isEqualTo("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ");
        assertThat(Totp.base32Decode(secret)).isEqualTo(RFC_KEY);
    }

    @Test
    void acceptsCurrentAndNeighbourStepsOnly() {
        String secret = Totp.newSecret();
        long now = 1_800_000_000L;
        long step = now / Totp.PERIOD_SECONDS;
        byte[] key = Totp.base32Decode(secret);

        assertThat(Totp.verify(secret, Totp.code(key, step, 6), now, null)).hasValue(step);
        assertThat(Totp.verify(secret, Totp.code(key, step - 1, 6), now, null)).hasValue(step - 1);
        assertThat(Totp.verify(secret, Totp.code(key, step + 1, 6), now, null)).hasValue(step + 1);
        assertThat(Totp.verify(secret, Totp.code(key, step - 3, 6), now, null)).isEmpty();
    }

    @Test
    void aCodeCannotBeUsedTwice() {
        String secret = Totp.newSecret();
        long now = 1_800_000_000L;
        String code = Totp.code(Totp.base32Decode(secret), now / Totp.PERIOD_SECONDS, 6);

        OptionalLong first = Totp.verify(secret, code, now, null);
        assertThat(first).isPresent();
        assertThat(Totp.verify(secret, code, now + 5, first.getAsLong())).isEmpty();
    }

    @Test
    void rejectsMalformedCodes() {
        String secret = Totp.newSecret();
        assertThat(Totp.verify(secret, "12345", 1_800_000_000L, null)).isEmpty();
        assertThat(Totp.verify(secret, "abcdef", 1_800_000_000L, null)).isEmpty();
        assertThat(Totp.verify(secret, null, 1_800_000_000L, null)).isEmpty();
    }

    @Test
    void otpauthUriHasTheAuthenticatorFormat() {
        assertThat(Totp.otpauthUri("PSP Dashboard", "parking-admin", "ABC"))
                .isEqualTo("otpauth://totp/PSP%20Dashboard:parking-admin?secret=ABC&issuer=PSP%20Dashboard"
                        + "&algorithm=SHA1&digits=6&period=30");
    }
}
