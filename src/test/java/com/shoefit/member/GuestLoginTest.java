package com.shoefit.member;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.shoefit.measurement.FootMeasurementRepository;
import com.shoefit.measurement.FootMeasurerTest;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// 게스트 수는 DB 에서 세므로 다른 테스트와 섞이지 않게 이 클래스만 쓰는 메모리 DB 를 쓴다.
@SpringBootTest(properties = {
        "shoefit.guest-login.enabled=true",
        "shoefit.guest-login.max-per-hour=4",
        "shoefit.guest-login.max-per-ip-per-hour=2",
        "spring.datasource.url=jdbc:h2:mem:guesttest;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1"})
@AutoConfigureMockMvc
class GuestLoginTest {

    static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 0x10, 'J', 'F', 'I', 'F', 0, 1};

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired MemberRepository memberRepository;
    @Autowired FootMeasurementRepository measurementRepository;
    @Autowired GuestAccountService guestAccountService;
    @Autowired com.shoefit.measurement.RulerCheckRepository rulerRepository;
    @Autowired EntityManager em;
    @Autowired TransactionTemplate tx;

    static RequestPostProcessor from(String ip) {
        return r -> { r.setRemoteAddr(ip); return r; };
    }

    @BeforeEach
    void 게스트를_모두_지운다() {
        tx.executeWithoutResult(s -> em.createQuery("update Member m set m.createdAt = :old where m.kakaoId like 'guest-%'")
                .setParameter("old", LocalDateTime.now().minusDays(30)).executeUpdate());
        guestAccountService.purgeExpired();
    }

    @Test
    void 게스트는_매번_다른_계정이다() throws Exception {
        mvc.perform(get("/auth/options")).andExpect(jsonPath("$.guest").value(true)).andExpect(jsonPath("$.kakao").value(false));

        MvcResult a = mvc.perform(get("/guest/login").with(from("10.0.0.1"))).andExpect(status().isFound())
                .andExpect(redirectedUrl("/measure.html")).andReturn();
        MvcResult b = mvc.perform(get("/guest/login").with(from("10.0.0.2"))).andExpect(status().isFound()).andReturn();
        String meA = mvc.perform(get("/api/me").session((MockHttpSession) a.getRequest().getSession()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String meB = mvc.perform(get("/api/me").session((MockHttpSession) b.getRequest().getSession()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(meA).isNotEqualTo(meB);
    }

    @Test
    void 같은_IP는_시간당_정해진_수만큼만_만든다() throws Exception {
        mvc.perform(get("/guest/login").with(from("10.0.1.1"))).andExpect(status().isFound());
        mvc.perform(get("/guest/login").with(from("10.0.1.1"))).andExpect(status().isFound());
        mvc.perform(get("/guest/login").with(from("10.0.1.1")))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"));
        // 다른 IP 는 계속 된다.
        mvc.perform(get("/guest/login").with(from("10.0.1.2"))).andExpect(status().isFound());
    }

    @Test
    void 전체_정원은_최근_1시간_기준이라_시간이_지나면_다시_열린다() throws Exception {
        for (int i = 0; i < 4; i++) {
            mvc.perform(get("/guest/login").with(from("10.0.2." + i))).andExpect(status().isFound());
        }
        mvc.perform(get("/guest/login").with(from("10.0.2.9"))).andExpect(status().isServiceUnavailable());

        // 만든 지 1시간이 지난 것으로 바꾸면 창에서 빠져 다시 만들 수 있다(예전 누적 카운터는 재시작 전까지 막혔다).
        tx.executeWithoutResult(s -> em.createQuery("update Member m set m.createdAt = :t where m.kakaoId like 'guest-%'")
                .setParameter("t", LocalDateTime.now().minusMinutes(61)).executeUpdate());
        mvc.perform(get("/guest/login").with(from("10.0.2.9"))).andExpect(status().isFound());
    }

    @Test
    void 보관_시간이_지난_게스트는_기록과_함께_지워진다() throws Exception {
        MockHttpSession session = (MockHttpSession) mvc.perform(get("/guest/login").with(from("10.0.3.1")))
                .andExpect(status().isFound()).andReturn().getRequest().getSession();
        // 사진 2장 → 측정(문진·추천 10개) → 결제 주문까지 만들어 FK 로 얽힌 기록을 남긴다.
        String[] keys = new String[2];
        for (int i = 0; i < 2; i++) {
            keys[i] = json.readTree(mvc.perform(multipart("/api/photos").file(new MockMultipartFile("file", "f.jpg", "image/jpeg", JPEG))
                    .session(session).with(csrf())).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString())
                    .get("photoKey").asText();
        }
        Map<String, Object> req = Map.of("leftPhotoKey", keys[0], "rightPhotoKey", keys[1],
                "left", FootMeasurerTest.footOnPaper(262, 100, 0), "right", FootMeasurerTest.footOnPaper(264, 101, 0),
                "archType", "LOW", "survey", Map.of("shoeType", "RUNNING", "usualSize", 265));
        long measurementId = json.readTree(mvc.perform(post("/api/measurements").session(session).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(req)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).get("id").asLong();
        mvc.perform(post("/api/payments").session(session).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"measurementId\":" + measurementId + "}")).andExpect(status().isOk());
        mvc.perform(post("/api/measurements/" + measurementId + "/ruler").session(session).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"rulerLengthMm\":263}")).andExpect(status().isOk());

        long guests = memberRepository.count();
        tx.executeWithoutResult(s -> em.createQuery("update Member m set m.createdAt = :t where m.kakaoId like 'guest-%'")
                .setParameter("t", LocalDateTime.now().minusHours(7)).executeUpdate());

        assertThat(guestAccountService.purgeExpired()).isEqualTo(1);
        assertThat(memberRepository.count()).isEqualTo(guests - 1);
        assertThat(measurementRepository.findById(measurementId)).isEmpty();
        // 자로 잰 길이는 보정 자료로 남고, 누구 것인지는 끊긴다.
        assertThat(rulerRepository.findByMeasurementId(measurementId)).get()
                .satisfies(r -> assertThat(r.getMemberId()).isZero());
    }
}
