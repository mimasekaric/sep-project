package com.sep.parkingservice.order;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import com.sep.parkingservice.payment.PspClient;
import com.sep.parkingservice.session.ParkingSessionRepository;
import com.sep.parkingservice.vehicle.Vehicle;
import com.sep.parkingservice.vehicle.VehicleRepository;
import com.sep.parkingservice.zone.ParkingZone;
import com.sep.parkingservice.zone.ParkingZoneRepository;
import com.sep.parkingservice.zone.PriceCalculator;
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
        BigDecimal amount = price(zone, start, durationMinutes);
        return new QuoteResponse(amount, zone.getCurrency(), start, start.plusSeconds(durationMinutes * 60L));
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
        if (sessions.existsByVehicleIdAndEndTimeAfter(vehicle.getId(), Instant.now())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This vehicle already has an active parking");
        }

        ParkingOrder order = new ParkingOrder();
        order.setMerchantOrderId(UUID.randomUUID()); // MERCHANT_ORDER_ID for the PSP (spec: random)
        order.setVehicle(vehicle);
        order.setZone(zone);
        order.setType(OrderType.NEW);
        order.setDurationMinutes(request.durationMinutes());
        order.setAmount(price(zone, Instant.now(), request.durationMinutes()));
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

    /** Zone rule: minimum and maximum parking duration. */
    private static void checkDuration(ParkingZone zone, int minutes) {
        if (minutes < zone.getMinDurationMinutes() || minutes > zone.getMaxDurationMinutes()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Duration in this zone must be between "
                    + zone.getMinDurationMinutes() + " and " + zone.getMaxDurationMinutes() + " minutes");
        }
    }

    private BigDecimal price(ParkingZone zone, Instant start, int minutes) {
        BigDecimal amount = priceCalculator.calculate(tariffs.findByZoneId(zone.getId()), start, minutes);
        // the PSP accepts only amounts > 0
        if (amount.signum() == 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Parking is free at this time (outside the charging hours)");
        }
        return amount;
    }
}
