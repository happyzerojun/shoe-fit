package com.shoefit;

import com.shoefit.member.MemberService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oauth2Login;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class ApiSecurityTest {

    @Autowired MockMvc mvc;
    @Autowired MemberService memberService;

    @Test
    void 신발_모델_목록은_로그인_없이_지금_쓰는_28개가_보인다() throws Exception {
        mvc.perform(get("/api/shoe-models"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(28));
    }

    @Test
    void 로그인_안_하면_내_정보는_401() throws Exception {
        mvc.perform(get("/api/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void 로그인하면_내_정보를_본다() throws Exception {
        Long id = memberService.loginWithKakao("kakao-me", "영준").getId();
        mvc.perform(get("/api/me").with(oauth2Login().attributes(a -> {
                    a.put("memberId", id);
                    a.put("nickname", "영준");
                })))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nickname").value("영준"));
    }
}
