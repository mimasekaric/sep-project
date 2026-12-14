package com.sep.parkingservice.payment;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import com.sep.parkingservice.order.OrderStatus;
import com.sep.parkingservice.order.ParkingOrder;
import com.sep.parkingservice.order.ParkingOrderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;

/**
 * Special case 5 (delayed confirmation): the parking system does not rely only on the webhook or the redirect.
 * Orders that are still PENDING some time after they were created are checked with the PSP status API
 * (payment-contracts.md, section 5), and the answer is applied exactly like a webhook.
 * <p>
 * The first check runs right after startup, so orders that were paid while this service was down are found too.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PaymentStatusChecker {

    private final ParkingOrderRepository orders;
    private final PspClient pspClient;
    private final PaymentResultService paymentResultService;

    /** Give the webhook this much time before asking the PSP ourselves. */
    @Value("${psp.status-check.after}")
    private Duration after;

    @Scheduled(initialDelayString = "10s", fixedDelayString = "${psp.status-check.every}")
    public void checkPendingOrders() {
        List<ParkingOrder> pending = orders.findByStatusAndCreatedAtBefore(OrderStatus.PENDING,
                Instant.now().minus(after));
        for (ParkingOrder order : pending) {
            try {
                PspWebhook status = pspClient.status(order.getMerchantOrderId());
                if (status == null) {
                    // the PSP never got this order (e.g. we crashed right after saving it) - it can never be paid
                    paymentResultService.markUnknownAtPsp(order.getMerchantOrderId());
                } else {
                    // same checks as for a webhook; CREATED / PENDING are ignored and asked again next time
                    paymentResultService.handle(status);
                }
            } catch (RestClientException e) {
                // PSP is down - stop this round, the next round tries again
                log.warn("PSP status check failed, will retry: {}", e.getMessage());
                return;
            } catch (RuntimeException e) {
                // a problem with this one order must not stop the check of the other orders
                log.warn("Status check of order {} failed, will retry: {}", order.getMerchantOrderId(),
                        e.getMessage());
            }
        }
    }
}
