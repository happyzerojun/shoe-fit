package com.shoefit.payment;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class TossPaymentGatewayTest {

    MockRestServiceServer toss;
    TossPaymentGateway gateway;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        toss = MockRestServiceServer.bindTo(builder).build();
        gateway = new TossPaymentGateway("test_sk_dummy", builder);
    }

    @Test
    void 승인_요청에_주문번호를_멱등키로_보내고_서버_금액을_보낸다() {
        toss.expect(requestTo("https://api.tosspayments.com/v1/payments/confirm"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Idempotency-Key", "order-1"))
                .andExpect(jsonPath("$.amount").value(2900))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));
        gateway.confirm("pk", "order-1", 2900);
        toss.verify();
    }

    @Test
    void 승인이_5xx로_끝나도_토스에서_이미_승인됐으면_성공으로_본다() {
        toss.expect(requestTo("https://api.tosspayments.com/v1/payments/confirm")).andRespond(withServerError());
        toss.expect(requestTo("https://api.tosspayments.com/v1/payments/orders/order-2"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("{\"orderId\":\"order-2\",\"status\":\"DONE\",\"totalAmount\":2900}", MediaType.APPLICATION_JSON));
        gateway.confirm("pk", "order-2", 2900);
        toss.verify();
    }

    @Test
    void 승인이_5xx이고_조회해도_완료가_아니면_실패() {
        toss.expect(requestTo("https://api.tosspayments.com/v1/payments/confirm")).andRespond(withServerError());
        toss.expect(requestTo("https://api.tosspayments.com/v1/payments/orders/order-3"))
                .andRespond(withSuccess("{\"orderId\":\"order-3\",\"status\":\"ABORTED\",\"totalAmount\":2900}", MediaType.APPLICATION_JSON));
        assertThatThrownBy(() -> gateway.confirm("pk", "order-3", 2900)).isInstanceOf(PaymentFailedException.class);
    }

    @Test
    void 조회한_금액이_다르면_실패() {
        toss.expect(requestTo("https://api.tosspayments.com/v1/payments/confirm")).andRespond(withServerError());
        toss.expect(requestTo("https://api.tosspayments.com/v1/payments/orders/order-4"))
                .andRespond(withSuccess("{\"orderId\":\"order-4\",\"status\":\"DONE\",\"totalAmount\":100}", MediaType.APPLICATION_JSON));
        assertThatThrownBy(() -> gateway.confirm("pk", "order-4", 2900)).isInstanceOf(PaymentFailedException.class);
    }

    @Test
    void 카드_거절_같은_4xx는_조회하지_않고_바로_실패() {
        toss.expect(requestTo("https://api.tosspayments.com/v1/payments/confirm")).andRespond(withBadRequest());
        assertThatThrownBy(() -> gateway.confirm("pk", "order-5", 2900)).isInstanceOf(PaymentFailedException.class);
        toss.verify();
    }

    @Test
    void 라이브_키나_빈_키로는_만들_수_없다() {
        assertThatThrownBy(() -> new TossPaymentGateway("live_sk_x")).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new TossPaymentGateway("")).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void 결제_방식은_정확히_mock_또는_toss만_받는다() {
        assertThat(PaymentGatewayConfig.create("mock", "")).isInstanceOf(MockPaymentGateway.class);
        assertThat(PaymentGatewayConfig.create("toss", "test_sk_x")).isInstanceOf(TossPaymentGateway.class);
        for (String bad : new String[]{"Mock", "toss ", "tos", "", "live"}) {
            assertThatThrownBy(() -> PaymentGatewayConfig.create(bad, "test_sk_x")).isInstanceOf(IllegalStateException.class);
        }
    }
}
