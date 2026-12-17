package com.shoefit.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.shoefit.common.ErrorResponse;
import com.shoefit.common.FixedWindowRateLimiter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Set;

/**
 * 요청 수 제한(분당 고정 창, 서버 메모리). Spring Security 앞에서 돌아 로그인 시작(/oauth2/**)처럼
 * 보안 필터가 세션을 만드는 요청도 먼저 거른다.
 *
 *  - /api/**                        : 회원(없으면 IP)당 분당 apiPerMinute, 그중 쓰기(POST 등)는 writesPerMinute
 *  - /guest/** /oauth2/** /login/** /r/** : IP 당 분당 authPerMinute
 *  - 로그인 안 한 요청 전체           : 합쳐서 분당 anonymousGlobalPerMinute
 *    (X-Forwarded-For 는 위조할 수 있어 IP 를 바꿔 가며 보내면 IP 별 제한을 피한다. 전체 상한이 마지막 방어선이다.)
 *  - 정적 파일, /actuator/health, /error 는 세지 않는다.
 *
 * 넘으면 429 + Retry-After. /api 는 ErrorResponse JSON 으로 답한다.
 */
public class RateLimitFilter extends OncePerRequestFilter {

    private static final Duration MINUTE = Duration.ofMinutes(1);
    private static final Set<String> SAFE_METHODS = Set.of("GET", "HEAD", "OPTIONS");

    private final FixedWindowRateLimiter limiter;
    private final ObjectMapper objectMapper;
    private final int apiPerMinute;
    private final int writesPerMinute;
    private final int authPerMinute;
    private final int anonymousGlobalPerMinute;

    public RateLimitFilter(FixedWindowRateLimiter limiter, ObjectMapper objectMapper,
                           int apiPerMinute, int writesPerMinute, int authPerMinute, int anonymousGlobalPerMinute) {
        this.limiter = limiter;
        this.objectMapper = objectMapper;
        this.apiPerMinute = apiPerMinute;
        this.writesPerMinute = writesPerMinute;
        this.authPerMinute = authPerMinute;
        this.anonymousGlobalPerMinute = anonymousGlobalPerMinute;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String path = request.getRequestURI();
        boolean api = path.startsWith("/api/");
        boolean auth = path.startsWith("/guest/") || path.startsWith("/oauth2/") || path.startsWith("/login/") || path.startsWith("/r/");
        boolean other = path.startsWith("/auth/") || path.startsWith("/dev/");
        if (!api && !auth && !other) {
            chain.doFilter(request, response);
            return;
        }

        String ip = request.getRemoteAddr();
        Long memberId = sessionMemberId(request);
        String who = memberId != null ? "m:" + memberId : "ip:" + ip;

        FixedWindowRateLimiter.Result r = FixedWindowRateLimiter.Result.ALLOWED;
        if (memberId == null) r = limiter.tryAcquire("anon-global", anonymousGlobalPerMinute, MINUTE);
        if (r.allowed() && auth) r = limiter.tryAcquire("auth:" + ip, authPerMinute, MINUTE);
        if (r.allowed() && (api || other)) r = limiter.tryAcquire("api:" + who, apiPerMinute, MINUTE);
        if (r.allowed() && api && !SAFE_METHODS.contains(request.getMethod())) {
            r = limiter.tryAcquire("write:" + who, writesPerMinute, MINUTE);
        }

        if (r.allowed()) {
            chain.doFilter(request, response);
            return;
        }
        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(r.retryAfterSeconds()));
        if (api) {
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            objectMapper.writeValue(response.getOutputStream(),
                    new ErrorResponse("TOO_MANY_REQUESTS", "요청이 너무 많아요. 잠시 뒤 다시 시도해 주세요."));
        } else {
            response.setContentType("text/plain;charset=UTF-8");
            response.getWriter().write("요청이 너무 많아요. 잠시 뒤 다시 시도해 주세요.");
        }
    }

    // 보안 필터보다 앞이라 SecurityContextHolder 가 아직 비어 있다. 세션에 저장된 로그인 정보를 직접 읽는다(세션을 새로 만들지 않음).
    private static Long sessionMemberId(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) return null;
        Object ctx = session.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY);
        if (ctx instanceof SecurityContext sc) {
            Authentication a = sc.getAuthentication();
            if (a != null && a.getPrincipal() instanceof OAuth2User u && u.getAttribute("memberId") instanceof Number n) {
                return n.longValue();
            }
        }
        return null;
    }
}
