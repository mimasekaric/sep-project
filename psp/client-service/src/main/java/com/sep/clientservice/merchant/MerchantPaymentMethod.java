package com.sep.clientservice.merchant;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * A payment method a merchant is subscribed to.
 */
@Entity
@Table(name = "merchant_payment_method")
@Getter
@Setter
@NoArgsConstructor
public class MerchantPaymentMethod {
    @EmbeddedId
    private MerchantPaymentMethodId id;

    @MapsId("paymentMethodId")
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "payment_method_id")
    private PaymentMethod paymentMethod;

    /** At least one method of a merchant must stay active (spec) - enforced in the service layer. */
    @Column(nullable = false)
    private boolean active = true;

    /** Encrypted method specific settings (bank MERCHANT_ID, PayPal account, wallet, ...). */
    @Column(columnDefinition = "text")
    private String configEnc;
}
