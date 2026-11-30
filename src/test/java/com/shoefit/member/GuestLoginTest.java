package com.shoefit.member;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {"shoefit.guest-login.enabled=true", "shoefit.guest-login.max-per-process=3"})
@AutoConfigureMockMvc
class GuestLoginTest {

    @Autowired MockMvc mvc;

    @Test
    void 게스트는_매번_다른_계정이고_정원을_넘으면_막힌다() throws Exception {
        mvc.perform(get("/auth/options")).andExpect(jsonPath("$.guest").value(true)).andExpect(jsonPath("$.kakao").value(false));

        MvcResult a = mvc.perform(get("/guest/login")).andExpect(status().isFound())
                .andExpect(redirectedUrl("/measure.html")).andReturn();
        MvcResult b = mvc.perform(get("/guest/login")).andExpect(status().isFound()).andReturn();
        String meA = mvc.perform(get("/api/me").session((MockHttpSession) a.getRequest().getSession()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String meB = mvc.perform(get("/api/me").session((MockHttpSession) b.getRequest().getSession()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(meA).isNotEqualTo(meB);

        mvc.perform(get("/guest/login")).andExpect(status().isFound());
        mvc.perform(get("/guest/login")).andExpect(status().isServiceUnavailable());
    }
}
