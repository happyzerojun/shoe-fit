package com.shoefit.member;

import com.shoefit.config.OAuthHttpClients;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.client.userinfo.DefaultOAuth2UserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

/** 카카오 사용자 정보를 받아 회원으로 저장하고, 세션 principal 의 이름을 회원 id 로 둔다. */
@Service
public class KakaoOAuth2UserService extends DefaultOAuth2UserService {

    private final MemberService memberService;

    public KakaoOAuth2UserService(MemberService memberService) {
        this.memberService = memberService;
        setRestOperations(OAuthHttpClients.userInfoRestTemplate());   // 카카오가 느릴 때 스레드가 묶이지 않게(연결 3초, 응답 5초)
    }

    @Override
    public OAuth2User loadUser(OAuth2UserRequest request) throws OAuth2AuthenticationException {
        OAuth2User kakaoUser = super.loadUser(request);
        KakaoProfile profile = KakaoProfile.from(kakaoUser.getAttributes());
        Member member = memberService.loginWithKakao(profile.id(), profile.nickname());

        Map<String, Object> attributes = Map.of(
                "memberId", member.getId(),
                "nickname", member.getNickname());
        return new DefaultOAuth2User(
                List.of(new SimpleGrantedAuthority("ROLE_" + member.getRole().name())),
                attributes,
                "memberId");
    }

    record KakaoProfile(String id, String nickname) {
        @SuppressWarnings("unchecked")
        static KakaoProfile from(Map<String, Object> attrs) {
            String id = String.valueOf(attrs.get("id"));
            String nickname = null;
            Object account = attrs.get("kakao_account");
            if (account instanceof Map<?, ?> acc && acc.get("profile") instanceof Map<?, ?> profile) {
                nickname = (String) ((Map<String, Object>) profile).get("nickname");
            }
            if (nickname == null && attrs.get("properties") instanceof Map<?, ?> props) {
                nickname = (String) ((Map<String, Object>) props).get("nickname");
            }
            return new KakaoProfile(id, nickname);
        }
    }
}
