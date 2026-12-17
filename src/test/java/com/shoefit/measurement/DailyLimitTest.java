package com.shoefit.measurement;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.shoefit.member.MemberService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.Map;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oauth2Login;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {"shoefit.photo.max-per-day=3", "shoefit.measurement.max-per-day=1"})
@AutoConfigureMockMvc
class DailyLimitTest {

    @Autowired MockMvc mvc;
    @Autowired MemberService memberService;
    @Autowired ObjectMapper json;

    RequestPostProcessor as(Long id) {
        return oauth2Login().attributes(a -> a.put("memberId", id));
    }

    org.springframework.test.web.servlet.ResultActions upload(Long id) throws Exception {
        return mvc.perform(multipart("/api/photos").file(new MockMultipartFile("file", "f.jpg", "image/jpeg", MeasurementApiTest.JPEG))
                .with(as(id)).with(csrf()));
    }

    String key(Long id) throws Exception {
        return json.readTree(upload(id).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString())
                .get("photoKey").asText();
    }

    @Test
    void 하루_사진_업로드_수를_넘으면_429() throws Exception {
        Long id = memberService.loginWithKakao("kakao-daily-photo", "사진").getId();
        for (int i = 0; i < 3; i++) upload(id).andExpect(status().isCreated());
        upload(id).andExpect(status().isTooManyRequests()).andExpect(jsonPath("$.code").value("DAILY_LIMIT"));
        // 다른 회원은 영향 없음
        upload(memberService.loginWithKakao("kakao-daily-photo-2", "사진2").getId()).andExpect(status().isCreated());
    }

    @Test
    void 하루_측정_수를_넘으면_429() throws Exception {
        Long id = memberService.loginWithKakao("kakao-daily-measure", "측정").getId();
        Map<String, Object> first = Map.of("leftPhotoKey", key(id), "rightPhotoKey", key(id),
                "left", FootMeasurerTest.footOnPaper(262, 100, 0), "right", FootMeasurerTest.footOnPaper(264, 101, 0),
                "archType", "LOW", "survey", Map.of("shoeType", "RUNNING", "usualSize", 265));
        mvc.perform(post("/api/measurements").with(as(id)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(first))).andExpect(status().isCreated());

        Map<String, Object> second = Map.of("leftPhotoKey", "a.jpeg", "rightPhotoKey", "b.jpeg",
                "left", FootMeasurerTest.footOnPaper(262, 100, 0), "right", FootMeasurerTest.footOnPaper(264, 101, 0),
                "archType", "LOW", "survey", Map.of("shoeType", "RUNNING", "usualSize", 265));
        mvc.perform(post("/api/measurements").with(as(id)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(second)))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("DAILY_LIMIT"));
    }
}
