package com.shoefit.config;

import com.shoefit.member.MemberService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oauth2Login;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class BodySizeLimitTest {

    @Autowired MockMvc mvc;
    @Autowired MemberService memberService;

    RequestPostProcessor me() {
        Long id = memberService.loginWithKakao("kakao-body-limit", "본문").getId();
        return oauth2Login().attributes(a -> a.put("memberId", id));
    }

    @Test
    void JSON_본문이_64KB를_넘으면_읽기_전에_413() throws Exception {
        String big = "{\"x\":\"" + "a".repeat(70_000) + "\"}";
        mvc.perform(post("/api/measurements").with(me()).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(big))
                .andExpect(status().isPayloadTooLarge())
                .andExpect(jsonPath("$.code").value("BODY_TOO_LARGE"));
    }

    @Test
    void 깊게_중첩된_JSON은_파서가_거절한다() throws Exception {
        // 모르는 필드는 원래 무시되므로(제약이 없으면 422 검증 오류), 400 이 나오면 파서 한도가 막은 것이다.
        String deep = "{\"unknown\":" + "[".repeat(30) + "]".repeat(30) + "}";
        mvc.perform(post("/api/measurements").with(me()).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(deep))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_JSON"));
    }

    @Test
    void 너무_긴_문자열은_파서가_거절한다() throws Exception {
        String longString = "{\"leftPhotoKey\":\"" + "k".repeat(5_000) + "\"}";
        mvc.perform(post("/api/measurements").with(me()).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(longString))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_JSON"));
    }

    @Test
    void 사진_업로드는_64KB를_넘어도_multipart_한도로만_막는다() throws Exception {
        byte[] photo = Arrays.copyOf(new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0}, 200_000);
        mvc.perform(multipart("/api/photos").file(new MockMultipartFile("file", "f.jpg", "image/jpeg", photo))
                        .with(me()).with(csrf()))
                .andExpect(status().isCreated());
    }

    @Test
    void 길이를_안_밝힌_chunked_본문도_읽다가_한도에서_끊는다() throws Exception {
        var raw = new MockHttpServletRequest("POST", "/api/measurements");
        raw.setContentType("application/json");
        raw.setContent(new byte[100]);
        HttpServletRequest chunked = new HttpServletRequestWrapper(raw) {
            @Override public long getContentLengthLong() { return -1; }
            @Override public int getContentLength() { return -1; }
        };
        var filter = new BodySizeLimitFilter(10);
        assertThatThrownBy(() -> filter.doFilter(chunked, new MockHttpServletResponse(),
                (req, res) -> req.getInputStream().readAllBytes()))
                .isInstanceOf(BodySizeLimitFilter.BodyTooLargeException.class);
        // 한도 안이면 그대로 읽힌다.
        var ok = new MockHttpServletRequest("POST", "/api/x");
        ok.setContent(new byte[5]);
        var res = new MockHttpServletResponse();
        new BodySizeLimitFilter(10).doFilter(ok, res, (req, r) -> assertThat(req.getInputStream().readAllBytes()).hasSize(5));
    }
}
