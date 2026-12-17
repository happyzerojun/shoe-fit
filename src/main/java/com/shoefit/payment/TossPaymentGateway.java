package com.shoefit.payment;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;

/**
 * 토스페이먼츠 결제 승인 API. shoefit.payment.mode=toss 이고 테스트 시크릿 키(test_sk_...)가 있을 때만 쓴다.
 * 라이브 키(live_sk_)는 사업자등록 전이라 거부한다.
 *
 * 승인이 시간 초과·5xx 로 끝나면 "토스는 승인했는데 우리는 실패로 아는" 상태가 될 수 있다.
 * 그래서 실패라고 답하기 전에 주문 번호로 결제를 조회해서 DONE 이고 금액이 맞으면 성공으로 본다.
 * (엔드포인트·필드 이름은 토스 문서 기준, 실제 키로는 아직 확인하지 않음)
 */
@Slf4j
public class TossPaymentGateway implements PaymentGateway {

    private final RestClient client;

    public TossPaymentGateway(String secretKey) {
        this(secretKey, RestClient.builder().requestFactory(timeouts()));
    }

    // 테스트가 MockRestServiceServer 를 붙일 수 있게 builder 를 받는다.
    TossPaymentGateway(String secretKey, RestClient.Builder builder) {
        if (secretKey == null || !secretKey.startsWith("test_")) {
            throw new IllegalStateException("사업자등록 전에는 토스 테스트 키(test_)만 쓸 수 있다. TOSS_SECRET_KEY 를 확인하라.");
        }
        String basic = Base64.getEncoder().encodeToString((secretKey + ":").getBytes(StandardCharsets.UTF_8));
        this.client = builder
                .baseUrl("https://api.tosspayments.com")
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Basic " + basic)
                .build();
    }

    private static SimpleClientHttpRequestFactory timeouts() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(3_000);
        factory.setReadTimeout(10_000);   // 승인 API 가 느릴 때 스레드가 무한정 묶이지 않게
        return factory;
    }

    /** amount 는 서버가 저장한 주문 금액이다(PaymentService). 브라우저가 보낸 값을 PG 로 넘기지 않는다. */
    @Override
    public void confirm(String paymentKey, String orderId, int amount) {
        try {
            client.post().uri("/v1/payments/confirm")
                    .contentType(MediaType.APPLICATION_JSON)
                    // 같은 주문을 다시 보내도 한 번만 처리되게(토스 멱등키 헤더, 문서 기준·미검증).
                    .header("Idempotency-Key", orderId)
                    .body(Map.of("paymentKey", paymentKey, "orderId", orderId, "amount", amount))
                    .retrieve()
                    .toBodilessEntity();
        } catch (HttpServerErrorException | ResourceAccessException uncertain) {
            log.warn("toss confirm uncertain, checking order status orderId={}", orderId, uncertain);
            if (!approvedOnToss(orderId, amount)) {
                throw new PaymentFailedException("결제 승인에 실패했어요. 잠시 뒤 다시 시도해 주세요.");
            }
        } catch (RestClientException e) {
            throw new PaymentFailedException("결제 승인에 실패했어요. 잠시 뒤 다시 시도해 주세요.");
        }
    }

    private boolean approvedOnToss(String orderId, int amount) {
        try {
            Map<?, ?> p = client.get().uri("/v1/payments/orders/{orderId}", orderId).retrieve().body(Map.class);
            return p != null && "DONE".equals(p.get("status"))
                    && p.get("totalAmount") instanceof Number total && total.intValue() == amount
                    && orderId.equals(p.get("orderId"));
        } catch (RestClientException e) {
            log.error("toss order status check failed. RECONCILE orderId={}", orderId, e);
            return false;
        }
    }

    @Override
    public String mode() {
        return "toss";
    }
}
