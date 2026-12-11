package com.sep.bankservice.qr;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** Examples are taken from the NBS IPS QR guidelines (ips.nbs.rs). */
class IpsQrValidatorTest {

    private final IpsQrValidator validator = new IpsQrValidator();

    /** The "correct text" example of the NBS validator API. */
    private static final String NBS_EXAMPLE = "K:PR|V:01|C:1|R:845000000040484987|N:JP EPS BEOGRAD\nBALKANSKA 13"
            + "|I:RSD3596,13|P:MRO MACKATOVI\nZUPSKA 13\nBEOGRAD 6|SF:189|S:UPLATA PO RACUNU ZA EL. ENERGIJU"
            + "|RO:97163220000111111111000";

    private static final String VALID = "K:PR|V:01|C:1|R:265000100000000681|N:Online Parking d.o.o.|I:RSD351,60|SF:221";

    @Test
    void nbsExampleIsValid() {
        assertThat(validator.validate(NBS_EXAMPLE)).isEmpty();
    }

    @Test
    void minimalCodeIsValid() {
        assertThat(validator.validate(VALID)).isEmpty();
    }

    @Test
    void cannotEndWithPipe() {
        assertThat(validator.validate(VALID + "|")).isNotEmpty();
    }

    @Test
    void mandatoryTagMissing() {
        assertThat(validator.validate("K:PR|V:01|C:1|R:265000100000000681|N:Parking|SF:221"))
                .contains("Mandatory tag I is missing");
    }

    @Test
    void tagsInWrongOrder() {
        // I before R
        assertThat(validator.validate("K:PR|V:01|C:1|I:RSD10,00|R:265000100000000681|N:Parking|SF:221")).isNotEmpty();
    }

    @Test
    void emptyOptionalTagIsNotAllowed() {
        assertThat(validator.validate(VALID + "|S:")).isNotEmpty();
    }

    @Test
    void accountNumbers() {
        // NBS examples 840-955845-10, 165-55-74, 310-1234567891211-86 and our bank's parking account
        assertThat(IpsQrValidator.accountControlNumberOk("840000000095584510")).isTrue();
        assertThat(IpsQrValidator.accountControlNumberOk("165000000000005574")).isTrue();
        assertThat(IpsQrValidator.accountControlNumberOk("310123456789121186")).isTrue();
        assertThat(IpsQrValidator.accountControlNumberOk("265000100000000681")).isTrue();
        assertThat(IpsQrValidator.accountControlNumberOk("265000100000000682")).isFalse();
        // with dashes is not allowed
        assertThat(validator.validate(VALID.replace("R:265000100000000681", "R:265-0001000000006-81"))).isNotEmpty();
    }

    @Test
    void amounts() {
        assertThat(validator.validate(VALID.replace("RSD351,60", "RSD1025,1"))).isEmpty();
        assertThat(validator.validate(VALID.replace("RSD351,60", "RSD1025,"))).isEmpty();
        assertThat(validator.validate(VALID.replace("RSD351,60", "RSD,01"))).isNotEmpty();    // NBS: incorrect
        assertThat(validator.validate(VALID.replace("RSD351,60", "RSD351.60"))).isNotEmpty(); // decimal point
        assertThat(validator.validate(VALID.replace("RSD351,60", "EUR3,00"))).isNotEmpty();   // only RSD
        assertThat(validator.validate(VALID.replace("RSD351,60", "RSD0,00"))).isNotEmpty();
    }

    @Test
    void model97References() {
        assertThat(IpsQrValidator.model97Ok("14123412")).isTrue();                 // NBS: |RO:9714123412
        assertThat(IpsQrValidator.model97Ok("163220000111111111000")).isTrue();
        assertThat(validator.validate(VALID + "|RO:9763220000111111111000")).isNotEmpty(); // NBS: not model 97
        assertThat(validator.validate(VALID + "|RO:009714123")).isEmpty();          // NBS: 00 = no model
    }
}
