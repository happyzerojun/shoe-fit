package com.shoefit.payment;

/**
 * 사업자등록 전 기본값. 실제 돈이 오가지 않는다. "mock_" 로 시작하는 paymentKey 만 승인한다.
 * PaymentGatewayConfig 가 PAYMENT_MODE=mock 일 때 만든다.
 */
public class MockPaymentGateway implements PaymentGateway {

    @Override
    public void confirm(String paymentKey, String orderId, int amount) {
        if (paymentKey == null || !paymentKey.startsWith("mock_")) {
            throw new PaymentFailedException("목업 결제 키가 아니에요.");
        }
    }

    @Override
    public String mode() {
        return "mock";
    }
}
