package com.sep.clientservice.merchant;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface MerchantPaymentMethodRepository extends JpaRepository<MerchantPaymentMethod, MerchantPaymentMethodId> {

    List<MerchantPaymentMethod> findByIdMerchantId(String merchantId);
}
