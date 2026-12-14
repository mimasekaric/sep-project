package com.sep.transactionservice.transaction;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface PaymentTransactionRepository extends JpaRepository<PaymentTransaction, Long> {

    Optional<PaymentTransaction> findByPublicId(UUID publicId);

    Optional<PaymentTransaction> findByMerchantIdAndMerchantOrderId(String merchantId, String merchantOrderId);
    /** Next STAN from the database sequence (V2__stan_sequence.sql): unique even with several service instances. */
    @Query(value = "SELECT nextval('stan_seq')", nativeQuery = true)
    Long nextStan();
    /** STAN is unique in the PSP (one sequence), so it finds exactly one transaction. */
    Optional<PaymentTransaction> findByStan(Long stan);

    Optional<PaymentTransaction> findByPaymentId(String paymentId);

    /** Status check by GLOBAL_TRANSACTION_ID (spec 6b), only among the merchant's own transactions. */
    Optional<PaymentTransaction> findByMerchantIdAndGlobalTransactionId(String merchantId, String globalTransactionId);

}
