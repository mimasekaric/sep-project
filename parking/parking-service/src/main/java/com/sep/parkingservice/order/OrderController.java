package com.sep.parkingservice.order;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/parking")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;
    private final ParkingOrderRepository orders;

    /** GET /api/parking/quote?zoneId=2&durationMinutes=60 */
    @GetMapping("/quote")
    public QuoteResponse quote(@RequestParam Long zoneId, @RequestParam int durationMinutes) {
        return orderService.quote(zoneId, durationMinutes);
    }

    /** Start parking: creates the order and returns the PSP payment URL the browser is redirected to. */
    @PostMapping("/orders")
    @ResponseStatus(HttpStatus.CREATED)
    public OrderCreatedResponse create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody OrderRequest request) {
        return orderService.createOrder(Long.valueOf(jwt.getSubject()), request);
    }

    /** Payment history of the logged-in user. */
    @GetMapping("/orders")
    @Transactional(readOnly = true)
    public List<OrderResponse> myOrders(@AuthenticationPrincipal Jwt jwt) {
        return orders.findByVehicleUserIdOrderByCreatedAtDesc(Long.valueOf(jwt.getSubject())).stream()
                .map(OrderResponse::from)
                .toList();
    }

    /**
     * Status of one order, for the SUCCESS / FAILED / ERROR page after the PSP redirect. The page always asks here,
     * because anyone can open the redirect URL - only the webhook changes the status.
     */
    @GetMapping("/orders/{merchantOrderId}")
    @Transactional(readOnly = true)
    public OrderResponse one(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID merchantOrderId) {
        return orders.findByMerchantOrderIdAndVehicleUserId(merchantOrderId, Long.valueOf(jwt.getSubject()))
                .map(OrderResponse::from)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));
    }
}
