package com.shoefit.recommend;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface FitFeedbackRepository extends JpaRepository<FitFeedback, Long> {
    Optional<FitFeedback> findByRecommendationId(Long recommendationId);
}
