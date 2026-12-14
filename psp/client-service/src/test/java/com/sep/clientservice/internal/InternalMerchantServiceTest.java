package com.sep.clientservice.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.sep.clientservice.client.Client;
import com.sep.clientservice.common.FieldEncryption;
import com.sep.clientservice.internal.InternalDtos.MerchantDetails;
import com.sep.clientservice.merchant.Merchant;
import com.sep.clientservice.merchant.MerchantPaymentMethodRepository;
import com.sep.clientservice.merchant.MerchantPaymentMethodService;
import com.sep.clientservice.merchant.MerchantRepository;

/** The client's HMAC (webhook) secret goes only to notification-service (PCI DSS 7). */
class InternalMerchantServiceTest {

    private static final String MERCHANT_ID = "PARKING-001";

    private final MerchantRepository merchants = mock(MerchantRepository.class);
    private final MerchantPaymentMethodRepository merchantMethods = mock(MerchantPaymentMethodRepository.class);
    private final MerchantPaymentMethodService methodSettings = mock(MerchantPaymentMethodService.class);
    private final FieldEncryption encryption = mock(FieldEncryption.class);
    private final InternalMerchantService service =
            new InternalMerchantService(merchants, merchantMethods, methodSettings, encryption);

    @BeforeEach
    void merchantExists() {
        Client client = new Client();
        client.setId(1L);
        client.setName("Online Parking");
        client.setHmacSecretEnc("v1:encrypted");
        client.setWebhookUrl("https://parking-gateway:8080/api/psp-webhook/payments");
        Merchant merchant = new Merchant();
        merchant.setClient(client);
        merchant.setMerchantId(MERCHANT_ID);
        merchant.setName("Online Parking");

        when(merchants.findByMerchantId(MERCHANT_ID)).thenReturn(Optional.of(merchant));
        when(methodSettings.decryptedSettings(MERCHANT_ID)).thenReturn(Map.of());
        when(methodSettings.incompleteMethodIds(MERCHANT_ID)).thenReturn(Set.of());
        when(merchantMethods.findByIdMerchantIdAndActiveTrue(MERCHANT_ID)).thenReturn(List.of());
        when(encryption.decrypt("v1:encrypted")).thenReturn("dev-hmac-secret-parking");
    }

    @Test
    void notificationServiceGetsTheHmacSecret() {
        MerchantDetails details = service.details(MERCHANT_ID, "notification-service");

        assertThat(details.hmacSecret()).isEqualTo("dev-hmac-secret-parking");
        assertThat(details.webhookUrl()).isEqualTo("https://parking-gateway:8080/api/psp-webhook/payments");
    }

    @ParameterizedTest
    @ValueSource(strings = {"transaction-service", "card-plugin", "qr-plugin", "status-check-service"})
    void otherServicesGetNoHmacSecretAndItIsNotEvenDecrypted(String caller) {
        MerchantDetails details = service.details(MERCHANT_ID, caller);

        assertThat(details.hmacSecret()).isNull();
        // the rest of the answer is unchanged
        assertThat(details.merchantId()).isEqualTo(MERCHANT_ID);
        assertThat(details.webhookUrl()).isEqualTo("https://parking-gateway:8080/api/psp-webhook/payments");
        verify(encryption, never()).decrypt(anyString());
    }
}
