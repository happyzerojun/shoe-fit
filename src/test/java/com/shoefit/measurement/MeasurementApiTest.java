package com.shoefit.measurement;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.shoefit.member.MemberService;
import com.shoefit.photo.PhotoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oauth2Login;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class MeasurementApiTest {

    static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 0x10, 'J', 'F', 'I', 'F', 0, 1};

    @Autowired MockMvc mvc;
    @Autowired MemberService memberService;
    @Autowired ObjectMapper json;
    @Autowired PhotoRepository photoRepository;
    @Value("${shoefit.photo.dir}") String photoDir;

    Long me;
    Long other;

    @BeforeEach
    void setUp() {
        me = memberService.loginWithKakao("kakao-measure-me", "나").getId();
        other = memberService.loginWithKakao("kakao-measure-other", "남").getId();
    }

    RequestPostProcessor as(Long memberId) {
        return oauth2Login().attributes(a -> a.put("memberId", memberId));
    }

    String upload(Long memberId) throws Exception {
        String body = mvc.perform(multipart("/api/photos")
                        .file(new MockMultipartFile("file", "foot.jpg", "image/jpeg", JPEG))
                        .with(as(memberId)).with(csrf()))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(body).get("photoKey").asText();
    }

    Map<String, Object> request(String leftKey, String rightKey) {
        Map<String, Object> req = new HashMap<>();
        req.put("leftPhotoKey", leftKey);
        req.put("rightPhotoKey", rightKey);
        req.put("left", FootMeasurerTest.footOnPaper(262, 100, 0));
        req.put("right", FootMeasurerTest.footOnPaper(265, 101, 1));
        req.put("archType", "NORMAL");
        req.put("survey", Map.of("shoeType", "RUNNING", "usualSize", 265,
                "discomforts", List.of("새끼발가락 눌림"), "weeklyKm", "10-20"));
        return req;
    }

    @Test
    void 사진_두_장을_올리고_측정하면_내_기록으로_조회된다() throws Exception {
        String body = mvc.perform(post("/api/measurements").with(as(me)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(request(upload(me), upload(me)))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.archType").value("NORMAL"))
                .andExpect(jsonPath("$.survey.discomforts[0]").value("새끼발가락 눌림"))
                .andReturn().getResponse().getContentAsString();
        long id = json.readTree(body).get("id").asLong();

        mvc.perform(get("/api/measurements/" + id).with(as(me)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.survey.usualSize").value(265));
        mvc.perform(get("/api/measurements").with(as(me)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(id));
    }

    @Test
    void 남의_측정_기록은_404() throws Exception {
        String body = mvc.perform(post("/api/measurements").with(as(me)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(request(upload(me), upload(me)))))
                .andReturn().getResponse().getContentAsString();
        long id = json.readTree(body).get("id").asLong();

        mvc.perform(get("/api/measurements/" + id).with(as(other)))
                .andExpect(status().isNotFound());
    }

    @Test
    void 남의_사진_키로는_측정할_수_없다() throws Exception {
        mvc.perform(post("/api/measurements").with(as(me)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(request(upload(other), upload(me)))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("PHOTO_NOT_FOUND"));
    }

    @Test
    void 이미지가_아닌_파일은_확장자를_속여도_거부한다() throws Exception {
        mvc.perform(multipart("/api/photos")
                        .file(new MockMultipartFile("file", "foot.jpg", "image/jpeg", "<script>".getBytes()))
                        .with(as(me)).with(csrf()))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("UNSUPPORTED_IMAGE"));
    }

    @Test
    void CSRF_토큰_없는_측정_요청은_막힌다() throws Exception {
        mvc.perform(post("/api/measurements").with(as(me))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void 측정에_쓴_사진은_바로_지워지고_다시_쓸_수_없다() throws Exception {
        String left = upload(me), right = upload(me);
        assertThat(Files.exists(Path.of(photoDir, left))).isTrue();
        mvc.perform(post("/api/measurements").with(as(me)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(request(left, right))))
                .andExpect(status().isCreated());

        // 서버는 사진을 읽지 않으므로 측정 직후 파일과 행을 지운다(개인정보).
        assertThat(Files.exists(Path.of(photoDir, left))).isFalse();
        assertThat(Files.exists(Path.of(photoDir, right))).isFalse();
        assertThat(photoRepository.findByStorageKeyAndMemberId(left, me)).isEmpty();

        mvc.perform(post("/api/measurements").with(as(me)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(request(left, right))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("PHOTO_NOT_FOUND"));
    }

    @Test
    void 왼발과_오른발에_같은_사진을_쓸_수_없다() throws Exception {
        String key = upload(me);
        mvc.perform(post("/api/measurements").with(as(me)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(request(key, key))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("SAME_PHOTO"));
    }

    @Test
    void 점이_빠지면_422() throws Exception {
        Map<String, Object> req = request(upload(me), upload(me));
        req.remove("left");
        mvc.perform(post("/api/measurements").with(as(me)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(req)))
                .andExpect(status().isUnprocessableEntity());
    }
}
