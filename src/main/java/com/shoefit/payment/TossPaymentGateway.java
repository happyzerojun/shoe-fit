package com.shoefit.payment;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;

/**
 * 토스페이먼츠 결제 승인 API. shoefit.payment.mode=toss 이고 테스트 시크릿 키(test_sk_...)가 있을 때만 쓴다.
 * 라이브 키(live_sk_)는 사업자등록 전이라 거부한다.
 */
@Component
@ConditionalOnProperty(name = "shoefit.payment.mode", havingValue = "toss")
public class TossPaymentGateway implements PaymentGateway {

    private final RestClient client;

    public TossPaymentGateway(@Value("${shoefit.payment.toss.secret-key}") String secretKey) {
        if (!secretKey.startsWith("test_")) {
            throw new IllegalStateException("사업자등록 전에는 토스 테스트 키(test_)만 쓸 수 있다.");
        }
        String basic = Base64.getEncoder().encodeToString((secretKey + ":").getBytes(StandardCharsets.UTF_8));
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(3_000);
        factory.setReadTimeout(10_000);   // 승인 API 가 느릴 때 스레드가 무한정 묶이지 않게
        this.client = RestClient.builder()
                .baseUrl("https://api.tosspayments.com")
                .requestFactory(factory)
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Basic " + basic)
                .build();
    }

    @Override
    public void confirm(String paymentKey, String orderId, int amount) {
        try {
            client.post().uri("/v1/payments/confirm")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("paymentKey", paymentKey, "orderId", orderId, "amount", amount))
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientException e) {
            throw new PaymentFailedException("결제 승인에 실패했어요. 잠시 뒤 다시 시도해 주세요.");
        }
    }

    @Override
    public String mode() {
        return "toss";
    }
}
