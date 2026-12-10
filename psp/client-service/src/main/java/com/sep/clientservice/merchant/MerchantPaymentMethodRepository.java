package com.sep.clientservice.merchant;

import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MerchantPaymentMethodRepository extends JpaRepository<MerchantPaymentMethod, MerchantPaymentMethodId> {

    @EntityGraph(attributePaths = "paymentMethod")
    List<MerchantPaymentMethod> findByIdMerchantId(String merchantId);

    @EntityGraph(attributePaths = "paymentMethod")
    List<MerchantPaymentMethod> findByIdMerchantIdAndActiveTrue(String merchantId);

    long countByIdMerchantIdAndActiveTrue(String merchantId);
}
