package com.shoefit.recommend;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.shoefit.measurement.FootMeasurerTest;
import com.shoefit.member.MemberService;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oauth2Login;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

/** 베타 기간(shoefit.beta.all-free=true)에는 결제 없이 10개를 모두 보여 주고, 사이즈 근거를 함께 싣는다. */
@SpringBootTest(properties = "shoefit.beta.all-free=true")
@AutoConfigureMockMvc
class BetaRecommendationApiTest {

    static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 0x10, 'J', 'F', 'I', 'F', 0, 1};

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired MemberService memberService;
    @Autowired com.shoefit.measurement.RulerCheckRepository rulerRepo;

    RequestPostProcessor as(Long id) {
        return oauth2Login().attributes(a -> a.put("memberId", id));
    }

    JsonNode call(org.springframework.test.web.servlet.RequestBuilder rb) throws Exception {
        return json.readTree(mvc.perform(rb).andReturn().getResponse().getContentAsString());
    }

    @Test
    void 베타에서는_결제_없이_10개와_근거가_보인다() throws Exception {
        Long me = memberService.loginWithKakao("kakao-beta-me", "나").getId();
        String[] keys = new String[2];
        for (int i = 0; i < 2; i++) {
            keys[i] = call(multipart("/api/photos").file(new MockMultipartFile("file", "f.jpg", "image/jpeg", JPEG))
                    .with(as(me)).with(csrf())).get("photoKey").asText();
        }
        Map<String, Object> req = Map.of("leftPhotoKey", keys[0], "rightPhotoKey", keys[1],
                "left", FootMeasurerTest.footOnPaper(262, 100, 0), "right", FootMeasurerTest.footOnPaper(264, 101, 0),
                "archType", "UNKNOWN", "survey", Map.of("shoeType", "RUNNING", "usualSize", 265, "discomforts", List.of(), "weeklyKm", "0-10"));
        long id = call(post("/api/measurements").with(as(me)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(req))).get("id").asLong();

        JsonNode recs = call(get("/api/measurements/" + id + "/recommendations").with(as(me)));
        assertThat(recs.get("beta").asBoolean()).isTrue();
        assertThat(recs.get("items").size()).isEqualTo(10);
        assertThat(recs.get("lockedCount").asInt()).isZero();
        assertThat(recs.get("usualSize").asInt()).isEqualTo(265);
        assertThat(recs.get("footLengthMm").asDouble()).isBetween(255.0, 265.0);
        JsonNode top = recs.get("items").get(0);
        assertThat(top.get("sizeBasis").asText()).startsWith("발 ").contains("러닝 여유 5mm").contains("→ " + top.get("sizeMm").asInt() + "mm");
        // 많이 달리지 않고 발바닥 모양도 모르면 템포화를 1순위로 두지 않는다.
        assertThat(top.get("category").asText()).isNotEqualTo("TEMPO");
        // 추천 후보는 지금 쓰는 모델만(단종·옛 측정법·한국 미판매 제외).
        for (JsonNode it : recs.get("items")) {
            assertThat(it.get("name").asText()).isNotIn("Pegasus 41", "Cloudsurfer 7", "Invincible 3", "Gel-Cumulus 27", "Gel-Cumulus 28");
        }

        // 자로 잰 길이: 저장하고 사진 측정값과의 차이를 돌려준다. 다시 보내면 덮어쓴다.
        JsonNode ruler = call(post("/api/measurements/" + id + "/ruler").with(as(me)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"rulerLengthMm\":263}"));
        assertThat(ruler.get("rulerLengthMm").asDouble()).isEqualTo(263.0);
        assertThat(ruler.get("differenceMm").asDouble()).isBetween(-8.0, 8.0);
        call(post("/api/measurements/" + id + "/ruler").with(as(me)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"rulerLengthMm\":264.5}"));
        assertThat(rulerRepo.findByMeasurementId(id)).get().extracting(r -> r.getRulerLengthMm().doubleValue()).isEqualTo(264.5);
        // 범위 밖 값과 남의 측정은 막는다.
        assertThat(mvc.perform(post("/api/measurements/" + id + "/ruler").with(as(me)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"rulerLengthMm\":90}")).andReturn().getResponse().getStatus()).isEqualTo(422);
        Long other = memberService.loginWithKakao("kakao-beta-other", "남").getId();
        assertThat(mvc.perform(post("/api/measurements/" + id + "/ruler").with(as(other)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"rulerLengthMm\":263}")).andReturn().getResponse().getStatus()).isEqualTo(404);
    }

    @Test
    void 보정_요약은_관리자만_본다() throws Exception {
        Long user = memberService.loginWithKakao("kakao-beta-user", "일반").getId();
        assertThat(mvc.perform(get("/admin/calibration").with(as(user))).andReturn().getResponse().getStatus()).isEqualTo(403);
        var res = mvc.perform(get("/admin/calibration").with(oauth2Login()
                .authorities(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_ADMIN"))
                .attributes(a -> a.put("memberId", user)))).andReturn().getResponse();
        assertThat(res.getStatus()).isEqualTo(200);
        assertThat(res.getContentAsString()).contains("rulerCount").contains("fitFeedback");
    }

    @Test
    void 첫_화면이_서버가_깼는지_확인할_수_있다() throws Exception {
        var res = mvc.perform(get("/api/ping").header("Origin", "https://happyzerojun.github.io")).andReturn().getResponse();
        assertThat(res.getStatus()).isEqualTo(200);
        assertThat(res.getContentAsString()).contains("\"ok\":true");
        assertThat(res.getHeader("Access-Control-Allow-Origin")).isEqualTo("https://happyzerojun.github.io");

        var other = mvc.perform(get("/api/ping").header("Origin", "https://evil.example")).andReturn().getResponse();
        assertThat(other.getHeader("Access-Control-Allow-Origin")).isNull();
    }
}
