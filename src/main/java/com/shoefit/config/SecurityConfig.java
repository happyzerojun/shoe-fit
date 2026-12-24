package com.shoefit.config;

import com.shoefit.member.KakaoOAuth2UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;

@Configuration
@RequiredArgsConstructor
public class SecurityConfig {

    /**
     * 스크립트는 우리 파일과 토스 결제 SDK 만. 인라인 스크립트·이벤트 속성은 없다(index.js, pay-success.js 로 옮김).
     * style 'unsafe-inline' 은 토스 결제창 SDK 가 스타일을 끼워 넣을 수 있어 남겼다(스크립트 실행은 못 함).
     * 토스 모드는 실제 결제창으로 아직 확인하지 않았다. 결제창이 안 뜨면 브라우저 콘솔의 CSP 위반 도메인을 여기에 더한다.
     */
    static final String CSP = String.join("; ",
            "default-src 'self'",
            "script-src 'self' https://js.tosspayments.com",
            "style-src 'self' 'unsafe-inline'",
            "img-src 'self' data: blob:",
            "connect-src 'self' https://*.tosspayments.com",
            "frame-src https://*.tosspayments.com",
            "object-src 'none'",
            "base-uri 'self'",
            "frame-ancestors 'none'");

    private final KakaoOAuth2UserService kakaoOAuth2UserService;

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/actuator/health", "/api/ping", "/api/shoe-models/**", "/error").permitAll()
                // 구매 링크는 본인 추천만 연다(남의 추천 엿보기·클릭 부풀리기 방지).
                .requestMatchers("/r/**").authenticated()
                .requestMatchers("/admin/**").hasRole("ADMIN")
                .requestMatchers("/api/**").authenticated()
                .anyRequest().permitAll())
            // SPA 가 XSRF-TOKEN 쿠키를 읽어 X-XSRF-TOKEN 헤더로 보낸다.
            .csrf(csrf -> csrf
                .csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse())
                .csrfTokenRequestHandler(new CsrfTokenRequestAttributeHandler()))
            // API 는 로그인 페이지로 리다이렉트하지 않고 401 을 돌려준다.
            .exceptionHandling(ex -> ex.defaultAuthenticationEntryPointFor(
                new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED),
                request -> request.getRequestURI().startsWith("/api/")))
            .oauth2Login(oauth -> oauth
                .tokenEndpoint(token -> token.accessTokenResponseClient(OAuthHttpClients.tokenClient()))
                .userInfoEndpoint(user -> user.userService(kakaoOAuth2UserService))
                .defaultSuccessUrl("/", true))
            .logout(logout -> logout.logoutUrl("/api/logout").logoutSuccessUrl("/"))
            .headers(headers -> headers
                .contentSecurityPolicy(csp -> csp.policyDirectives(CSP))
                .referrerPolicy(referrer -> referrer.policy(ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN)));
        return http.build();
    }
}
