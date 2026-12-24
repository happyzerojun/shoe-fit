package com.shoefit.recommend;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.shoefit.measurement.FootMeasurerTest;
import com.shoefit.member.MemberService;
import com.shoefit.payment.PaymentRepository;
import com.shoefit.payment.PaymentService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.List;
import java.util.Map;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oauth2Login;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "shoefit.beta.all-free=false")
@AutoConfigureMockMvc
class RecommendationPaymentApiTest {

    static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 0x10, 'J', 'F', 'I', 'F', 0, 1};

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired MemberService memberService;
    @Autowired PaymentService paymentService;
    @Autowired PaymentRepository paymentRepository;
    @Autowired AffiliateClickRepository clicks;

    Long me;
    Long other;
    long measurementId;

    RequestPostProcessor as(Long id) {
        return oauth2Login().attributes(a -> a.put("memberId", id));
    }

    JsonNode call(org.springframework.test.web.servlet.RequestBuilder rb) throws Exception {
        return json.readTree(mvc.perform(rb).andReturn().getResponse().getContentAsString());
    }

    @BeforeEach
    void measure() throws Exception {
        me = memberService.loginWithKakao("kakao-rec-me", "나").getId();
        other = memberService.loginWithKakao("kakao-rec-other", "남").getId();
        String[] keys = new String[2];
        for (int i = 0; i < 2; i++) {
            keys[i] = call(multipart("/api/photos").file(new MockMultipartFile("file", "f.jpg", "image/jpeg", JPEG))
                    .with(as(me)).with(csrf())).get("photoKey").asText();
        }
        Map<String, Object> req = Map.of("leftPhotoKey", keys[0], "rightPhotoKey", keys[1],
                "left", FootMeasurerTest.footOnPaper(262, 100, 0), "right", FootMeasurerTest.footOnPaper(264, 101, 0),
                "archType", "LOW", "survey", Map.of("shoeType", "RUNNING", "usualSize", 265, "discomforts", List.of("발볼 조임")));
        measurementId = call(post("/api/measurements").with(as(me)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(req))).get("id").asLong();
    }

    String recsUrl() {
        return "/api/measurements/" + measurementId + "/recommendations";
    }

    @Test
    void 결제_전엔_1개만_보이고_결제하면_10개가_보인다() throws Exception {
        mvc.perform(get(recsUrl()).with(as(me)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paid").value(false))
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].tier").value("FREE"))
                .andExpect(jsonPath("$.lockedCount").value(9));

        JsonNode ready = call(post("/api/payments").with(as(me)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"measurementId\":" + measurementId + "}"));
        assertThat(ready.get("amount").asInt()).isEqualTo(2900);
        assertThat(ready.get("mode").asText()).isEqualTo("mock");

        String orderId = ready.get("orderId").asText();
        mvc.perform(post("/api/payments/confirm").with(as(me)).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("paymentKey", "mock_" + orderId, "orderId", orderId, "amount", 2900))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paid").value(true));

        mvc.perform(get(recsUrl()).with(as(me)))
                .andExpect(jsonPath("$.paid").value(true))
                .andExpect(jsonPath("$.items.length()").value(10))
                .andExpect(jsonPath("$.lockedCount").value(0));

        // 새로고침으로 승인 요청이 다시 와도 성공(중복 처리 없음)
        mvc.perform(post("/api/payments/confirm").with(as(me)).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("paymentKey", "mock_" + orderId, "orderId", orderId, "amount", 2900))))
                .andExpect(status().isOk());
        // 이미 결제한 진단은 다시 주문을 만들 수 없다
        mvc.perform(post("/api/payments").with(as(me)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"measurementId\":" + measurementId + "}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("ALREADY_PAID"));
    }

    @Test
    void 금액을_바꿔_보내면_승인하지_않는다() throws Exception {
        String orderId = paymentService.ready(me, measurementId).orderId();
        mvc.perform(post("/api/payments/confirm").with(as(me)).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("paymentKey", "mock_x", "orderId", orderId, "amount", 100))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("AMOUNT_MISMATCH"));
    }

    @Test
    void 남의_측정으로는_추천도_주문도_안_된다() throws Exception {
        mvc.perform(get(recsUrl()).with(as(other))).andExpect(status().isNotFound());
        mvc.perform(post("/api/payments").with(as(other)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"measurementId\":" + measurementId + "}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void 결제_버튼을_동시에_10번_눌러도_주문은_하나다() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(10);
        CountDownLatch go = new CountDownLatch(1);
        List<Future<String>> fs = new java.util.ArrayList<>();
        for (int i = 0; i < 10; i++) fs.add(pool.submit(() -> { go.await(); return paymentService.ready(me, measurementId).orderId(); }));
        go.countDown();
        java.util.Set<String> orderIds = new java.util.HashSet<>();
        for (Future<String> f : fs) orderIds.add(f.get(10, TimeUnit.SECONDS));
        pool.shutdown();
        assertThat(orderIds).hasSize(1);
        assertThat(paymentRepository.findAll().stream().filter(p -> p.getMeasurementId() == measurementId)).hasSize(1);
    }

    @Test
    void 유료_추천_링크는_결제_전엔_열리지_않고_무료_링크는_클릭이_기록된다() throws Exception {
        JsonNode recs = call(get(recsUrl()).with(as(me)));
        long freeId = recs.get("items").get(0).get("id").asLong();
        long before = clicks.countByRecommendationId(freeId);
        mvc.perform(get("/r/" + freeId).with(as(me)))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", org.hamcrest.Matchers.startsWith("https://www.coupang.com/np/search?q=")));
        assertThat(clicks.countByRecommendationId(freeId)).isEqualTo(before + 1);
        mvc.perform(get("/r/" + (freeId + 1)).with(as(me))).andExpect(status().isNotFound());
    }

    @Test
    void 구매_링크는_로그인해야_열리고_남의_추천은_404() throws Exception {
        long freeId = call(get(recsUrl()).with(as(me))).get("items").get(0).get("id").asLong();
        // 로그인 안 한 브라우저는 쇼핑몰이 아니라 로그인으로 돌린다.
        mvc.perform(get("/r/" + freeId).accept(MediaType.TEXT_HTML))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("coupang"))));
        mvc.perform(get("/r/" + freeId).with(as(other))).andExpect(status().isNotFound());
        assertThat(clicks.countByRecommendationId(freeId)).isZero();
    }

    @Test
    void 같은_구매_링크를_연타해도_10분에_클릭은_1건만_남는다() throws Exception {
        long freeId = call(get(recsUrl()).with(as(me))).get("items").get(0).get("id").asLong();
        for (int i = 0; i < 5; i++) {
            mvc.perform(get("/r/" + freeId).with(as(me))).andExpect(status().isFound());
        }
        assertThat(clicks.countByRecommendationId(freeId)).isEqualTo(1);
    }

    @Test
    void 착화_후기는_본인만_남기고_다시_보내면_바뀐다() throws Exception {
        long freeId = call(get(recsUrl()).with(as(me))).get("items").get(0).get("id").asLong();
        String url = "/api/recommendations/" + freeId + "/feedback";
        mvc.perform(post(url).with(as(me)).with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{\"result\":\"TOO_SMALL\"}"))
                .andExpect(status().isOk());
        mvc.perform(post(url).with(as(me)).with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{\"result\":\"FIT\"}"))
                .andExpect(status().isOk());
        mvc.perform(post(url).with(as(other)).with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{\"result\":\"FIT\"}"))
                .andExpect(status().isNotFound());
    }
}
