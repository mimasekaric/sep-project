package com.sep.clientservice.merchant;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** The value of one field of a payment method for one merchant. */
@Entity
@Table(name = "merchant_method_config")
@Getter
@Setter
@NoArgsConstructor
public class MerchantMethodConfig {
    @EmbeddedId
    private MerchantMethodConfigId id;

    @MapsId("fieldId")
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "field_id")
    private PaymentMethodField field;

    /** Part of the foreign keys to the subscription and to the field (both of the same method). */
    @Column(name = "payment_method_id", nullable = false)
    private Long paymentMethodId;

    /** Plain text, or encrypted ({@code v1:...}) when the field is secret. */
    @Column(name = "field_value", nullable = false, columnDefinition = "text")
    private String fieldValue;
}
