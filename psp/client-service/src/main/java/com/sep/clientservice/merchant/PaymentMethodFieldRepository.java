package com.sep.clientservice.merchant;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PaymentMethodFieldRepository extends JpaRepository<PaymentMethodField, Long> {

    @EntityGraph(attributePaths = "paymentMethod")
    List<PaymentMethodField> findAllByOrderById();

    List<PaymentMethodField> findByPaymentMethodIdOrderById(Long paymentMethodId);

    Optional<PaymentMethodField> findByIdAndPaymentMethodId(Long id, Long paymentMethodId);

    boolean existsByPaymentMethodIdAndFieldKey(Long paymentMethodId, String fieldKey);
}
