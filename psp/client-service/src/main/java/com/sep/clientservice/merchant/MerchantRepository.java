package com.sep.clientservice.merchant;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

public interface MerchantRepository extends JpaRepository<Merchant, Long> {

    @EntityGraph(attributePaths = "client")
    Optional<Merchant> findByMerchantId(String merchantId);

    boolean existsByMerchantId(String merchantId);

    List<Merchant> findByClientIdOrderByName(Long clientId);

    /**
     * The merchant row locked until the end of the transaction (SELECT ... FOR UPDATE). Changes to the payment
     * methods of one merchant run one after another, so two parallel deactivations cannot leave none active.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from Merchant m where m.merchantId = :merchantId")
    Optional<Merchant> findForUpdate(@Param("merchantId") String merchantId);
}
