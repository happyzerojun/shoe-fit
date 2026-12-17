package com.shoefit.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.shoefit.common.FixedWindowRateLimiter;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;

import java.time.Clock;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class RateLimitFilterTest {

    // api 3, 쓰기 2, 로그인 계열 2, 로그인 안 한 요청 전체 6 (분당)
    final RateLimitFilter filter = new RateLimitFilter(new FixedWindowRateLimiter(1000, Clock.systemUTC()),
            new ObjectMapper(), 3, 2, 2, 6);

    MockHttpServletResponse call(String method, String path, String ip, MockHttpSession session) throws Exception {
        var req = new MockHttpServletRequest(method, path);
        req.setRemoteAddr(ip);
        if (session != null) req.setSession(session);
        var res = new MockHttpServletResponse();
        filter.doFilter(req, res, new MockFilterChain());
        return res;
    }

    static MockHttpSession loggedIn(long memberId) {
        var user = new DefaultOAuth2User(List.of(new SimpleGrantedAuthority("ROLE_USER")), Map.of("memberId", memberId), "memberId");
        var session = new MockHttpSession();
        session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY,
                new SecurityContextImpl(new OAuth2AuthenticationToken(user, user.getAuthorities(), "kakao")));
        return session;
    }

    @Test
    void api_는_IP당_분당_한도를_넘으면_429_JSON과_Retry_After() throws Exception {
        for (int i = 0; i < 3; i++) assertThat(call("GET", "/api/me", "1.1.1.1", null).getStatus()).isEqualTo(200);
        MockHttpServletResponse res = call("GET", "/api/me", "1.1.1.1", null);
        assertThat(res.getStatus()).isEqualTo(429);
        assertThat(res.getHeader("Retry-After")).isNotBlank();
        assertThat(res.getContentType()).startsWith("application/json");
        assertThat(res.getContentAsString()).contains("TOO_MANY_REQUESTS");
    }

    @Test
    void 쓰기는_따로_더_적게_센다() throws Exception {
        var me = loggedIn(1L);
        assertThat(call("POST", "/api/photos", "2.2.2.2", me).getStatus()).isEqualTo(200);
        assertThat(call("POST", "/api/photos", "2.2.2.2", me).getStatus()).isEqualTo(200);
        assertThat(call("POST", "/api/photos", "2.2.2.2", me).getStatus()).isEqualTo(429);
        // 거절된 쓰기도 전체 api 한도(3)는 하나 쓴다. 쓰기 한도가 먼저 걸린다는 것만 본다.
        assertThat(call("GET", "/api/me", "2.2.2.2", loggedIn(2L)).getStatus()).isEqualTo(200);
    }

    @Test
    void 로그인한_회원은_IP가_아니라_회원으로_센다() throws Exception {
        for (int i = 0; i < 3; i++) assertThat(call("GET", "/api/me", "3.3.3.3", loggedIn(7L)).getStatus()).isEqualTo(200);
        assertThat(call("GET", "/api/me", "3.3.3.3", loggedIn(7L)).getStatus()).isEqualTo(429);
        // 같은 IP(공용 와이파이)의 다른 회원은 영향을 받지 않는다.
        assertThat(call("GET", "/api/me", "3.3.3.3", loggedIn(8L)).getStatus()).isEqualTo(200);
    }

    @Test
    void 로그인_계열은_IP당_적게_허용하고_text로_답한다() throws Exception {
        assertThat(call("GET", "/oauth2/authorization/kakao", "4.4.4.4", null).getStatus()).isEqualTo(200);
        assertThat(call("GET", "/guest/login", "4.4.4.4", null).getStatus()).isEqualTo(200);
        MockHttpServletResponse res = call("GET", "/r/1", "4.4.4.4", null);
        assertThat(res.getStatus()).isEqualTo(429);
        assertThat(res.getContentType()).startsWith("text/plain");
    }

    @Test
    void IP를_바꿔_보내도_로그인_안_한_요청_전체_상한에_걸린다() throws Exception {
        for (int i = 0; i < 6; i++) assertThat(call("GET", "/auth/options", "5.5.5." + i, null).getStatus()).isEqualTo(200);
        assertThat(call("GET", "/auth/options", "5.5.5.99", null).getStatus()).isEqualTo(429);
        // 로그인한 회원은 전체 상한과 무관하다.
        assertThat(call("GET", "/api/me", "5.5.5.99", loggedIn(9L)).getStatus()).isEqualTo(200);
    }

    @Test
    void 정적_파일과_헬스체크는_세지_않는다() throws Exception {
        for (int i = 0; i < 20; i++) {
            assertThat(call("GET", "/app.css", "6.6.6.6", null).getStatus()).isEqualTo(200);
            assertThat(call("GET", "/actuator/health", "6.6.6.6", null).getStatus()).isEqualTo(200);
        }
    }
}
