package com.shoefit.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** 실제 앱에 필터가 Spring Security 보다 앞에 걸리는지(로그인 시작 요청도 막는지) 본다. */
@SpringBootTest(properties = {"shoefit.rate-limit.enabled=true", "shoefit.rate-limit.auth-per-minute=2"})
@AutoConfigureMockMvc
class RateLimitIntegrationTest {

    @Autowired MockMvc mvc;

    static RequestPostProcessor from(String ip) {
        return r -> { r.setRemoteAddr(ip); return r; };
    }

    @Test
    void 로그인_시작_요청도_IP당_한도를_넘으면_429() throws Exception {
        mvc.perform(get("/oauth2/authorization/kakao").with(from("9.9.9.1"))).andExpect(status().isFound());
        mvc.perform(get("/oauth2/authorization/kakao").with(from("9.9.9.1"))).andExpect(status().isFound());
        mvc.perform(get("/oauth2/authorization/kakao").with(from("9.9.9.1")))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"));
        mvc.perform(get("/actuator/health").with(from("9.9.9.1"))).andExpect(status().isOk());
    }
}
