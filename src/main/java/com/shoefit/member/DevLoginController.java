package com.shoefit.member;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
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
 * 카카오 키 없이 로컬에서 화면을 돌려 보기 위한 가짜 로그인.
 * local 프로필이고 shoefit.dev-login.enabled=true 일 때만 빈이 생긴다(기본 꺼짐). 배포는 기본(default) 프로필이라
 * 환경 변수 하나를 실수로 켜도 열리지 않는다. 켜지면 누구나 아무 계정으로 로그인되므로 배포에서는 절대 local 을 쓰지 않는다.
 */
@RestController
@RequiredArgsConstructor
@Profile("local")
@ConditionalOnProperty(name = "shoefit.dev-login.enabled", havingValue = "true")
public class DevLoginController {

    private final MemberService memberService;
    private final HttpSessionSecurityContextRepository contextRepository = new HttpSessionSecurityContextRepository();

    @GetMapping("/dev/login")
    public void login(@RequestParam(defaultValue = "테스터") String nickname,
                      HttpServletRequest request, HttpServletResponse response) throws IOException {
        Member member = memberService.loginWithKakao("dev-" + nickname, nickname);
        var user = new DefaultOAuth2User(
                List.of(new SimpleGrantedAuthority("ROLE_" + member.getRole().name())),
                Map.of("memberId", member.getId(), "nickname", member.getNickname()), "memberId");
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(new OAuth2AuthenticationToken(user, user.getAuthorities(), "dev"));
        request.getSession(true);
        request.changeSessionId(); // 세션 고정 공격 방지
        contextRepository.saveContext(context, request, response);
        response.sendRedirect("/measure.html");
    }
}
