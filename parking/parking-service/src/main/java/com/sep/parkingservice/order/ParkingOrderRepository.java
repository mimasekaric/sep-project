package com.sep.parkingservice.order;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ParkingOrderRepository extends JpaRepository<ParkingOrder, Long> {

    Optional<ParkingOrder> findByMerchantOrderId(UUID merchantOrderId);
}
