package com.shoefit.payment;

/** PG 승인 호출. PAYMENT_MODE=toss 면 TossPaymentGateway, mock 이면 MockPaymentGateway(PaymentGatewayConfig). */
public interface PaymentGateway {
    /** 승인 성공 시 정상 반환, 실패 시 PaymentFailedException. */
    void confirm(String paymentKey, String orderId, int amount);

    String mode();
}
