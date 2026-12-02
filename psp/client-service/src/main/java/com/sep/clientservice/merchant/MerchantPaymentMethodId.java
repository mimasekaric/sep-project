package com.sep.clientservice.merchant;

import java.io.Serializable;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Embeddable
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode
public class MerchantPaymentMethodId implements Serializable {

    @Column(name = "merchant_id")
    private String merchantId;

    @Column(name = "payment_method_id")
    private Long paymentMethodId;
}
