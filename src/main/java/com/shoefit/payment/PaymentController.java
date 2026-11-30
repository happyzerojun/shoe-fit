package com.shoefit.payment;

import com.shoefit.common.LoginMember;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/payments")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;

    @Value("${shoefit.payment.toss.client-key:}")
    private String tossClientKey;

    @PostMapping
    public Map<String, Object> ready(@LoginMember Long memberId, @Valid @RequestBody ReadyRequest req) {
        PaymentService.ReadyResponse r = paymentService.ready(memberId, req.measurementId());
        return Map.of("orderId", r.orderId(), "amount", r.amount(), "orderName", r.orderName(),
                "mode", r.mode(), "clientKey", "toss".equals(r.mode()) ? tossClientKey : "");
    }

    @PostMapping("/confirm")
    public PaymentService.ConfirmResponse confirm(@LoginMember Long memberId, @Valid @RequestBody ConfirmRequest req) {
        return paymentService.confirm(memberId, req.paymentKey(), req.orderId(), req.amount());
    }

    public record ReadyRequest(@NotNull @Positive Long measurementId) {}

    public record ConfirmRequest(@NotBlank String paymentKey, @NotBlank String orderId, @NotNull Integer amount) {}
}
