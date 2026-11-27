package com.shoefit.config;

import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** 화면이 POST 전에 CSRF 토큰을 받아 가는 곳. 토큰은 헤더(X-XSRF-TOKEN)로 돌려보낸다. */
@RestController
public class CsrfController {

    @GetMapping("/api/csrf")
    public CsrfResponse csrf(CsrfToken token) {
        return new CsrfResponse(token.getHeaderName(), token.getToken());
    }

    public record CsrfResponse(String headerName, String token) {}
}
