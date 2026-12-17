package com.shoefit.config;

import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.http.converter.FormHttpMessageConverter;
import org.springframework.security.oauth2.client.endpoint.RestClientAuthorizationCodeTokenResponseClient;
import org.springframework.security.oauth2.client.http.OAuth2ErrorResponseErrorHandler;
import org.springframework.security.oauth2.core.http.converter.OAuth2AccessTokenResponseHttpMessageConverter;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestTemplate;

/**
 * 카카오 로그인 때 서버가 카카오로 보내는 HTTP 호출(토큰 교환, 사용자 정보)의 시간 제한.
 * 기본값은 제한이 없어 카카오가 느려지면 요청 스레드가 계속 묶이고, 무료 서버의 적은 스레드가 금방 바닥난다.
 * 연결 3초, 응답 5초.
 */
public final class OAuthHttpClients {

    static final int CONNECT_TIMEOUT_MS = 3_000;
    static final int READ_TIMEOUT_MS = 5_000;

    private OAuthHttpClients() {}

    private static SimpleClientHttpRequestFactory factory() {
        SimpleClientHttpRequestFactory f = new SimpleClientHttpRequestFactory();
        f.setConnectTimeout(CONNECT_TIMEOUT_MS);
        f.setReadTimeout(READ_TIMEOUT_MS);
        return f;
    }

    /** 인가 코드 → 토큰 교환. 메시지 변환기·오류 처리는 Spring Security 기본 구성과 같게 둔다. */
    public static RestClientAuthorizationCodeTokenResponseClient tokenClient() {
        RestClient client = RestClient.builder()
                .requestFactory(factory())
                .messageConverters(c -> {
                    c.clear();
                    c.add(new FormHttpMessageConverter());
                    c.add(new OAuth2AccessTokenResponseHttpMessageConverter());
                })
                .defaultStatusHandler(new OAuth2ErrorResponseErrorHandler())
                .build();
        RestClientAuthorizationCodeTokenResponseClient tokenClient = new RestClientAuthorizationCodeTokenResponseClient();
        tokenClient.setRestClient(client);
        return tokenClient;
    }

    /** 사용자 정보 조회(DefaultOAuth2UserService 가 RestTemplate 을 쓴다). */
    public static RestTemplate userInfoRestTemplate() {
        RestTemplate rest = new RestTemplate(factory());
        rest.setErrorHandler(new OAuth2ErrorResponseErrorHandler());
        return rest;
    }
}
