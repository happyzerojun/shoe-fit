package com.shoefit.member;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "member")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Member {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "kakao_id", nullable = false, unique = true, length = 64)
    private String kakaoId;

    @Column(nullable = false, length = 50)
    private String nickname;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    private Member(String kakaoId, String nickname, LocalDateTime now) {
        this.kakaoId = kakaoId;
        this.nickname = nickname;
        this.role = Role.USER;
        this.createdAt = now;
    }

    /** 생성 시각은 주입한 Clock 기준(Asia/Seoul). 게스트 시간당 생성 수를 같은 기준으로 센다. */
    public static Member ofKakao(String kakaoId, String nickname, LocalDateTime now) {
        return new Member(kakaoId, nickname, now);
    }

    public void updateNickname(String nickname) {
        if (nickname != null && !nickname.isBlank()) {
            this.nickname = nickname;
        }
    }

    public boolean isDeleted() {
        return deletedAt != null;
    }

    public enum Role { USER, ADMIN }
}
