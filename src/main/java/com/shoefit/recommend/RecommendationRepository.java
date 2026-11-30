package com.shoefit.recommend;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RecommendationRepository extends JpaRepository<Recommendation, Long> {
    // idx_rec_measurement_tier (measurement_id, tier, rank_no)
    List<Recommendation> findByMeasurementIdOrderByRankNo(Long measurementId);

    boolean existsByMeasurementId(Long measurementId);
}
