package com.shoefit.payment;

/** PG 승인 호출. 토스 테스트 키가 있으면 TossPaymentGateway, 없으면 MockPaymentGateway. */
public interface PaymentGateway {
    /** 승인 성공 시 정상 반환, 실패 시 PaymentFailedException. */
    void confirm(String paymentKey, String orderId, int amount);

    String mode();
}
