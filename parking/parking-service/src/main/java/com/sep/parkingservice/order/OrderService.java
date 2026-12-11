package com.sep.parkingservice.order;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.sep.parkingservice.payment.PspClient;
import com.sep.parkingservice.session.ParkingSessionRepository;
import com.sep.parkingservice.vehicle.Vehicle;
import com.sep.parkingservice.vehicle.VehicleRepository;
import com.sep.parkingservice.zone.ParkingZone;
import com.sep.parkingservice.zone.ParkingZoneRepository;
import com.sep.parkingservice.zone.PriceCalculator;
import com.sep.parkingservice.zone.Tariff;
import com.sep.parkingservice.zone.TariffRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderService {

    private final ParkingZoneRepository zones;
    private final TariffRepository tariffs;
    private final VehicleRepository vehicles;
    private final ParkingSessionRepository sessions;
    private final ParkingOrderRepository orders;
    private final PriceCalculator priceCalculator;
    private final PspClient pspClient;

    /** Price shown to the user before paying (spec: automatic price calculation before the payment). */
    @Transactional(readOnly = true)
    public QuoteResponse quote(Long zoneId, int durationMinutes) {
        ParkingZone zone = findZone(zoneId);
        checkDuration(zone, durationMinutes);
        Instant start = Instant.now();
        PriceCalculator.Result price = price(zone, start, durationMinutes);
        return new QuoteResponse(price.amount(), zone.getCurrency(), start, price.endTime());
    }

    /**
     * Creates a new parking order with status PENDING and sends it to the PSP (transaction init, spec Table 1).
     * The session is NOT started here: it is activated only after the PSP confirms the payment (spec). The price is
     * calculated again on the server, so the browser cannot change it, and it is stored in the order, so the same
     * amount is sent to the PSP (spec: shown price = paid price).
     * Not @Transactional: the order must stay saved even if the PSP call fails (then it is marked ERROR).
     */
    public OrderCreatedResponse createOrder(Long userId, OrderRequest request) {
        ParkingZone zone = findZone(request.zoneId());
        Vehicle vehicle = vehicles.findByIdAndUserId(request.vehicleId(), userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Vehicle not found"));
        checkDuration(zone, request.durationMinutes());
        // a car that moved to ANOTHER zone can be paid there too; in the SAME zone a second ticket would get around
        // the zone's max duration and extension rules (spec), so the user must extend the existing parking
        if (sessions.existsByVehicleIdAndZoneIdAndEndTimeAfter(vehicle.getId(), zone.getId(), Instant.now())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "This vehicle already has an active parking in this zone - extend it instead");
        }

        ParkingOrder order = new ParkingOrder();
        order.setMerchantOrderId(UUID.randomUUID()); // MERCHANT_ORDER_ID for the PSP (spec: random)
        order.setVehicle(vehicle);
        order.setZone(zone);
        order.setType(OrderType.NEW);
        order.setDurationMinutes(request.durationMinutes());
        order.setAmount(price(zone, Instant.now(), request.durationMinutes()).amount());
        order.setCurrency(zone.getCurrency());
        order.setStatus(OrderStatus.PENDING);
        order = orders.save(order);

        PspClient.InitResponse psp;
        try {
            psp = pspClient.initPayment(order);
        } catch (RestClientException e) {
            log.warn("PSP init failed for order {}: {}", order.getMerchantOrderId(), e.getMessage());
            order.setStatus(OrderStatus.ERROR);
            orders.save(order);
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Payment service is not available, try again");
        }
        log.info("PSP transaction {} created for order {}", psp.transactionId(), order.getMerchantOrderId());
        return new OrderCreatedResponse(order.getMerchantOrderId(), order.getAmount(), order.getCurrency(),
                psp.paymentUrl());
    }

    private ParkingZone findZone(Long zoneId) {
        return zones.findById(zoneId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Zone not found"));
    }

    /** Zone rules: parking is bought in whole hours, between the zone's minimum and maximum duration. */
    private static void checkDuration(ParkingZone zone, int minutes) {
        if (minutes % 60 != 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Parking is paid by the hour");
        }
        if (minutes < zone.getMinDurationMinutes() || minutes > zone.getMaxDurationMinutes()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Duration in this zone must be between "
                    + zone.getMinDurationMinutes() / 60 + " and " + zone.getMaxDurationMinutes() / 60 + " hours");
        }
    }

    private PriceCalculator.Result price(ParkingZone zone, Instant start, int minutes) {
        List<Tariff> zoneTariffs = tariffs.findByZoneId(zone.getId());
        // outside the charging hours parking is free, so there is nothing to pay
        if (!priceCalculator.isChargingTime(zoneTariffs, start)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Parking is free at this time (outside the charging hours)");
        }
        return priceCalculator.calculate(zoneTariffs, start, minutes);
    }
}
