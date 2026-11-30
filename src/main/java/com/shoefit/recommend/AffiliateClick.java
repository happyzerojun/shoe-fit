package com.shoefit.recommend;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "affiliate_click")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AffiliateClick {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "recommendation_id", nullable = false)
    private Long recommendationId;

    @Column(name = "member_id")
    private Long memberId;

    @Column(name = "clicked_at", nullable = false)
    private LocalDateTime clickedAt;

    public AffiliateClick(Long recommendationId, Long memberId, LocalDateTime clickedAt) {
        this.recommendationId = recommendationId;
        this.memberId = memberId;
        this.clickedAt = clickedAt;
    }
}
