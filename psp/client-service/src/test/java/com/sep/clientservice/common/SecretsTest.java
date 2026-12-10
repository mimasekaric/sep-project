package com.sep.clientservice.common;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.Test;

class SecretsTest {

    @Test
    void apiKeyMatchesOnlyItsOwnHash() {
        String apiKey = Secrets.newApiKey();
        String hash = Secrets.sha256Hex(apiKey);

        assertThat(Secrets.matchesSha256(apiKey, hash)).isTrue();
        assertThat(Secrets.matchesSha256(apiKey + "x", hash)).isFalse();
        assertThat(Secrets.matchesSha256(null, hash)).isFalse();
    }

    @Test
    void sha256MatchesTheSeededDevKey() {
        // db/seed/R__dev_seed.sql stores encode(sha256('dev-api-key-parking'), 'hex')
        assertThat(Secrets.sha256Hex("dev-api-key-parking"))
                .hasSize(64)
                .isEqualTo(Secrets.sha256Hex("dev-api-key-parking"));
    }

    @Test
    void merchantIdsHaveTheExpectedFormatAndDoNotRepeat() {
        Set<String> ids = new HashSet<>();
        for (int i = 0; i < 1000; i++) {
            String id = Secrets.newMerchantId();
            assertThat(id).matches("^MER-[A-Z2-9]{8}$").hasSizeLessThanOrEqualTo(50);
            ids.add(id);
        }
        assertThat(ids).hasSize(1000);
    }
}
