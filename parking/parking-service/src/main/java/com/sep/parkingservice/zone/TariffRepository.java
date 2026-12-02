package com.sep.parkingservice.zone;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface TariffRepository extends JpaRepository<Tariff, Long> {

    List<Tariff> findByZoneId(Long zoneId);
}
