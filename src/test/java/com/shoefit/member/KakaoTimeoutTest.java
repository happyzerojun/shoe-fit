package com.shoefit.member;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.OAuth2AccessToken;

import java.net.ServerSocket;
import java.net.Socket;
import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class KakaoTimeoutTest {

    @Test
    void 카카오_사용자_정보_응답이_멈추면_5초_안팎에_포기한다() throws Exception {
        // 연결은 받지만 아무 응답도 보내지 않는 가짜 카카오
        try (ServerSocket silent = new ServerSocket(0)) {
            Thread acceptor = Thread.ofVirtual().start(() -> {
                try (Socket s = silent.accept()) {
                    Thread.sleep(30_000);
                } catch (Exception ignored) {
                }
            });
            ClientRegistration kakao = ClientRegistration.withRegistrationId("kakao")
                    .clientId("x").authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                    .redirectUri("{baseUrl}/login/oauth2/code/{registrationId}")
                    .authorizationUri("http://127.0.0.1/oauth/authorize").tokenUri("http://127.0.0.1/oauth/token")
                    .userInfoUri("http://127.0.0.1:" + silent.getLocalPort() + "/v2/user/me").userNameAttributeName("id")
                    .build();
            var token = new OAuth2AccessToken(OAuth2AccessToken.TokenType.BEARER, "t", Instant.now(), Instant.now().plusSeconds(60));

            Instant start = Instant.now();
            assertThatThrownBy(() -> new KakaoOAuth2UserService(null).loadUser(new OAuth2UserRequest(kakao, token)))
                    .isInstanceOf(RuntimeException.class);
            assertThat(Duration.between(start, Instant.now())).isBetween(Duration.ofSeconds(4), Duration.ofSeconds(10));
            acceptor.interrupt();
        }
    }
}
