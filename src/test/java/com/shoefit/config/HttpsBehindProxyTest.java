package com.shoefit.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.web.ServerProperties;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.web.server.Cookie;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;

/** 배포(기본 프로필)에서 Render 프록시 뒤 https 를 알아보고, 세션 쿠키가 Secure·HttpOnly·SameSite=Lax 인지 본다. */
@SpringBootTest
@AutoConfigureMockMvc
class HttpsBehindProxyTest {

    @Autowired MockMvc mvc;
    @Autowired ServerProperties server;

    @Test
    void 프록시가_https라고_알려_주면_HSTS를_보낸다() throws Exception {
        mvc.perform(get("/api/shoe-models").header("X-Forwarded-Proto", "https"))
                .andExpect(header().string("Strict-Transport-Security", org.hamcrest.Matchers.containsString("max-age=")));
        mvc.perform(get("/api/shoe-models"))
                .andExpect(header().doesNotExist("Strict-Transport-Security"));
    }

    @Test
    void 기본_프로필에서도_세션_쿠키는_Secure_HttpOnly_SameSite_Lax() {
        Cookie cookie = server.getServlet().getSession().getCookie();
        assertThat(cookie.getSecure()).isTrue();
        assertThat(cookie.getHttpOnly()).isTrue();
        assertThat(cookie.getSameSite()).isEqualTo(Cookie.SameSite.LAX);
        assertThat(server.getForwardHeadersStrategy()).isEqualTo(ServerProperties.ForwardHeadersStrategy.FRAMEWORK);
    }
}
