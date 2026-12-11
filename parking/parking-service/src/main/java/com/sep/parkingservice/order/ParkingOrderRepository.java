package com.sep.parkingservice.order;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

public interface ParkingOrderRepository extends JpaRepository<ParkingOrder, Long> {

    Optional<ParkingOrder> findByMerchantOrderId(UUID merchantOrderId);

    /** SELECT ... FOR UPDATE: used by the webhook, so the same order is never processed twice at the same time. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<ParkingOrder> findWithLockByMerchantOrderId(UUID merchantOrderId);

    /** Order of the logged-in user (result page after the payment). */
    Optional<ParkingOrder> findByMerchantOrderIdAndVehicleUserId(UUID merchantOrderId, Long userId);

    /** Payment history of a user (newest first). */
    List<ParkingOrder> findByVehicleUserIdOrderByCreatedAtDesc(Long userId);

    boolean existsByVehicleId(Long vehicleId);
}
