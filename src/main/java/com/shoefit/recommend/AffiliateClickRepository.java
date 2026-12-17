package com.shoefit.recommend;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;

public interface AffiliateClickRepository extends JpaRepository<AffiliateClick, Long> {
    // idx_click_rec (recommendation_id) 로 좁힌 뒤 회원·시각을 거른다. 추천 1건의 클릭은 많지 않다.
    boolean existsByRecommendationIdAndMemberIdAndClickedAtAfter(Long recommendationId, Long memberId, LocalDateTime since);

    long countByRecommendationId(Long recommendationId);
}
