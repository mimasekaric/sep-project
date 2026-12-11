package com.sep.bankservice.qr;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

class IpsQrGeneratorTest {

    private final IpsQrGenerator generator = new IpsQrGenerator(new IpsQrValidator());

    @Test
    void generatesTagsInOrder() {
        String text = generator.generate(new IpsQrData("265000100000000681", "Online Parking d.o.o.",
                new BigDecimal("351.6"), "221", "Parking", "00123"));
        assertThat(text).isEqualTo(
                "K:PR|V:01|C:1|R:265000100000000681|N:Online Parking d.o.o.|I:RSD351,60|SF:221|S:Parking|RO:00123");
    }

    @Test
    void optionalTagsWithoutValueAreLeftOut() {
        String text = generator.generate(new IpsQrData("265000100000000681", "Online Parking d.o.o.",
                new BigDecimal("100"), "221", null, ""));
        assertThat(text).isEqualTo("K:PR|V:01|C:1|R:265000100000000681|N:Online Parking d.o.o.|I:RSD100,00|SF:221");
    }

    @Test
    void refusesInvalidData() {
        // wrong control number of the account
        assertThatThrownBy(() -> generator.generate(new IpsQrData("265000100000000682", "Parking",
                new BigDecimal("100"), "221", null, null)))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
