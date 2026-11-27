package com.shoefit.member;

import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/me")
@RequiredArgsConstructor
public class MeController {

    private final MemberService memberService;

    @GetMapping
    public MeResponse me(@AuthenticationPrincipal OAuth2User principal) {
        Long memberId = ((Number) principal.getAttribute("memberId")).longValue();
        Member member = memberService.get(memberId);
        return new MeResponse(member.getId(), member.getNickname());
    }

    public record MeResponse(Long id, String nickname) {}
}
