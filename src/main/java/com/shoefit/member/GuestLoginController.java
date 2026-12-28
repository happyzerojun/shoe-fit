package com.shoefit.member;

import com.shoefit.funnel.FunnelCounts;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * 공개 데모용 게스트 체험. 누르는 사람마다 새 회원을 하나 만들어 세션에 로그인시킨다.
 * dev 로그인과 달리 닉네임으로 남의 계정에 들어갈 수 없다(매번 무작위 ID).
 * shoefit.guest-login.enabled=true 일 때만 동작. 무료 서버의 메모리 DB 가 차지 않게 시간당·IP당 생성 수를 제한한다
 * (GuestAccountService). 첫 화면이 링크로 부르므로 GET 이다. 남의 브라우저를 새 게스트로 로그인시키는 것(로그인 CSRF)
 * 말고는 해가 없고, 생성 수는 서버가 막는다.
 */
@RestController
public class GuestLoginController {

    private final GuestAccountService guestAccountService;
    private final boolean enabled;
    private final boolean kakaoConfigured;
    private final FunnelCounts funnelCounts;
    private final HttpSessionSecurityContextRepository contextRepository = new HttpSessionSecurityContextRepository();

    public GuestLoginController(GuestAccountService guestAccountService, FunnelCounts funnelCounts,
                                @Value("${shoefit.guest-login.enabled:false}") boolean enabled,
                                @Value("${spring.security.oauth2.client.registration.kakao.client-id:local-dev}") String kakaoClientId) {
        this.guestAccountService = guestAccountService;
        this.funnelCounts = funnelCounts;
        this.enabled = enabled;
        this.kakaoConfigured = !kakaoClientId.isBlank() && !"local-dev".equals(kakaoClientId);
    }

    /** 첫 화면이 어떤 로그인 버튼을 보여 줄지 정한다. */
    @GetMapping("/auth/options")
    public Map<String, Boolean> options() {
        return Map.of("guest", enabled, "kakao", kakaoConfigured);
    }

    @GetMapping("/guest/login")
    public void login(@RequestParam(required = false) String from, HttpServletRequest request, HttpServletResponse response) throws IOException {
        if (!enabled) {
            response.sendError(HttpStatus.NOT_FOUND.value());
            return;
        }
        GuestAccountService.Result result = guestAccountService.create(request.getRemoteAddr());
        if (result.member() == null) {
            response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(result.retryAfterSeconds()));
            response.sendError(result.full() ? HttpStatus.SERVICE_UNAVAILABLE.value() : HttpStatus.TOO_MANY_REQUESTS.value(),
                    "체험 인원이 가득 찼어요. 잠시 뒤 다시 시도해 주세요.");
            return;
        }
        Member member = result.member();
        var user = new DefaultOAuth2User(
                List.of(new SimpleGrantedAuthority("ROLE_" + member.getRole().name())),
                Map.of("memberId", member.getId(), "nickname", member.getNickname()), "memberId");
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(new OAuth2AuthenticationToken(user, user.getAuthorities(), "guest"));
        request.getSession(true);
        request.changeSessionId(); // 세션 고정 공격 방지
        contextRepository.saveContext(context, request, response);
        funnelCounts.start(request.getSession(), from);
        response.sendRedirect("/measure.html");
    }
}
