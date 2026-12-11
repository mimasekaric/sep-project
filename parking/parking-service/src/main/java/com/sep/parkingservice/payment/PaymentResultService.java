package com.sep.parkingservice.payment;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import com.sep.parkingservice.order.OrderStatus;
import com.sep.parkingservice.order.ParkingOrder;
import com.sep.parkingservice.order.ParkingOrderRepository;
import com.sep.parkingservice.session.ParkingSession;
import com.sep.parkingservice.session.ParkingSessionRepository;
import com.sep.parkingservice.session.SessionHistory;
import com.sep.parkingservice.session.SessionHistoryRepository;
import com.sep.parkingservice.session.SessionStatus;
import com.sep.parkingservice.zone.PriceCalculator;
import com.sep.parkingservice.zone.TariffRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Applies the payment result from the PSP to the order. The parking session is activated ONLY when the PSP says
 * SUCCESS (spec 6a). Safe to call many times with the same result (the PSP retries webhooks, and the status
 * check in PaymentStatusChecker can bring the same result again).
 */
@Service
@RequiredArgsConstructor
public class PaymentResultService {

    /** PCI DSS 10: transaction status changes go to the audit log. */
    private static final Logger AUDIT = LoggerFactory.getLogger("AUDIT");

    private final ParkingOrderRepository orders;
    private final ParkingSessionRepository sessions;
    private final SessionHistoryRepository sessionHistory;
    private final TariffRepository tariffs;
    private final PriceCalculator priceCalculator;

    @Value("${psp.merchant-id}")
    private String merchantId;

    @Transactional
    public void handle(PspWebhook webhook) {
        // the row is locked until the end of the transaction, so two copies of the same webhook arriving at the
        // same time are processed one after the other (the second one then sees the order is no longer PENDING)
        ParkingOrder order = orders.findWithLockByMerchantOrderId(webhook.merchantOrderId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Unknown order"));

        // already processed (retry of the same webhook) - nothing to do, the PSP just gets 200
        if (order.getStatus() != OrderStatus.PENDING) {
            return;
        }

        // spec: the amount and currency must not be changed on the way
        if (!merchantId.equals(webhook.merchantId())
                || new BigDecimal(webhook.amount()).compareTo(order.getAmount()) != 0
                || !order.getCurrency().equals(webhook.currency())) {
            order.setStatus(OrderStatus.ERROR);
            audit(order, webhook, "failure", "amount or currency does not match the order");
            return;
        }

        switch (webhook.status()) {
            case "SUCCESS" -> {
                order.setStatus(OrderStatus.PAID);
                order.setGlobalTransactionId(webhook.globalTransactionId()); // spec 6b
                order.setSession(activateSession(order));
            }
            case "FAILED", "EXPIRED" -> order.setStatus(OrderStatus.FAILED);
            case "CANCELLED" -> order.setStatus(OrderStatus.CANCELLED);
            case "ERROR" -> order.setStatus(OrderStatus.ERROR);
            default -> {
                return; // CREATED / PENDING are not final - wait for the next webhook
            }
        }
        audit(order, webhook, "success", null);
        // the order is saved at the end of the transaction (JPA dirty checking)
    }

    /** The PSP does not know the order (status check answered 404), so it can never be paid. */
    @Transactional
    public void markUnknownAtPsp(UUID merchantOrderId) {
        orders.findWithLockByMerchantOrderId(merchantOrderId)
                .filter(order -> order.getStatus() == OrderStatus.PENDING)
                .ifPresent(order -> {
                    order.setStatus(OrderStatus.ERROR);
                    AUDIT.atWarn()
                            .addKeyValue("event.action", "payment-status-check")
                            .addKeyValue("event.outcome", "failure")
                            .addKeyValue("event.reason", "order unknown at the PSP")
                            .addKeyValue("order.id", merchantOrderId)
                            .addKeyValue("order.status", order.getStatus())
                            .log("Order " + merchantOrderId + " is unknown at the PSP");
                });
    }

    /**
     * New parking starts now (when the payment is confirmed). The paid hours are used up only inside the charging
     * hours, so the end can move to the next charging day (PriceCalculator). The price is not changed here.
     */
    private ParkingSession activateSession(ParkingOrder order) {
        Instant now = Instant.now();
        ParkingSession session = new ParkingSession();
        session.setVehicle(order.getVehicle());
        session.setZone(order.getZone());
        session.setStartTime(now);
        Instant end = priceCalculator.calculate(tariffs.findByZoneId(order.getZone().getId()), now,
                order.getDurationMinutes()).endTime();
        session.setEndTime(end);
        session.setStatus(SessionStatus.ACTIVE);
        session = sessions.save(session);

        SessionHistory history = new SessionHistory();
        history.setSession(session);
        history.setStatus(session.getStatus());
        history.setEndTime(session.getEndTime());
        sessionHistory.save(history);
        return session;
    }

    private static void audit(ParkingOrder order, PspWebhook webhook, String outcome, String reason) {
        var event = "success".equals(outcome) ? AUDIT.atInfo() : AUDIT.atWarn();
        event.addKeyValue("event.action", "payment-status-received")
                .addKeyValue("event.outcome", outcome)
                .addKeyValue("event.reason", reason)
                .addKeyValue("transaction.id", webhook.transactionId())
                .addKeyValue("order.id", order.getMerchantOrderId())
                .addKeyValue("order.status", order.getStatus())
                .log("Payment status " + webhook.status() + " for order " + order.getMerchantOrderId());
    }
}
