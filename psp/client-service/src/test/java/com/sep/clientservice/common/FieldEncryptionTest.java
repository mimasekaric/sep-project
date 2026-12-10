package com.sep.clientservice.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class FieldEncryptionTest {

    private final FieldEncryption encryption = new FieldEncryption("test-key-test-key-test-key-test-key-0123");

    @Test
    void roundTripWithRandomIv() {
        String first = encryption.encrypt("JBSWY3DPEHPK3PXP");
        String second = encryption.encrypt("JBSWY3DPEHPK3PXP");

        assertThat(first).startsWith("v1:").isNotEqualTo(second).doesNotContain("JBSWY3DPEHPK3PXP");
        assertThat(encryption.decrypt(first)).isEqualTo("JBSWY3DPEHPK3PXP");
        assertThat(encryption.decrypt(second)).isEqualTo("JBSWY3DPEHPK3PXP");
    }

    @Test
    void rejectsAnotherKeyAndTamperedValues() {
        String stored = encryption.encrypt("secret");
        FieldEncryption other = new FieldEncryption("another-key-another-key-another-key-99");

        assertThatThrownBy(() -> other.decrypt(stored)).isInstanceOf(IllegalStateException.class);
        String tampered = stored.substring(0, stored.length() - 4) + (stored.endsWith("AAAA") ? "BBBB" : "AAAA");
        assertThatThrownBy(() -> encryption.decrypt(tampered)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void requiresALongKey() {
        assertThatThrownBy(() -> new FieldEncryption("short")).isInstanceOf(IllegalStateException.class);
    }
}
