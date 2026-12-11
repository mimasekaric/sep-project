package com.sep.parkingservice.vehicle;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface VehicleRepository extends JpaRepository<Vehicle, Long> {

    List<Vehicle> findByUserId(Long userId);

    /** Finds the vehicle only if it belongs to this user. */
    Optional<Vehicle> findByIdAndUserId(Long id, Long userId);

    boolean existsByUserIdAndLicensePlate(Long userId, String licensePlate);
}
