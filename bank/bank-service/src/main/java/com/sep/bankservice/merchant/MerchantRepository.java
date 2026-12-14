package com.sep.bankservice.merchant;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface MerchantRepository extends JpaRepository<Merchant, Long> {

    Optional<Merchant> findByMerchantId(String merchantId);

    /** The merchant who owns this account (tag R of a scanned QR code). */
    Optional<Merchant> findByAccountAccountNumber(String accountNumber);
}
