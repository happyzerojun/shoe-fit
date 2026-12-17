package com.shoefit.payment;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 결제 방식 고르기. PAYMENT_MODE 는 정확히 mock 또는 toss 여야 한다.
 * 예전엔 오타(예: "Toss", "tos")가 나면 조용히 mock 으로 떨어졌다. 이제는 서버가 뜨지 않아 배포 단계에서 바로 드러난다.
 */
@Configuration
public class PaymentGatewayConfig {

    @Bean
    PaymentGateway paymentGateway(@Value("${shoefit.payment.mode}") String mode,
                                  @Value("${shoefit.payment.toss.secret-key:}") String tossSecretKey) {
        return create(mode, tossSecretKey);
    }

    static PaymentGateway create(String mode, String tossSecretKey) {
        return switch (mode) {
            case "mock" -> new MockPaymentGateway();
            case "toss" -> new TossPaymentGateway(tossSecretKey);
            default -> throw new IllegalStateException(
                    "shoefit.payment.mode(PAYMENT_MODE) 는 mock 또는 toss 여야 한다. 지금 값: '" + mode + "'");
        };
    }
}
