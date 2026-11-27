package com.shoefit.measurement;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface FootMeasurementRepository extends JpaRepository<FootMeasurement, Long> {

    Optional<FootMeasurement> findByIdAndMemberId(Long id, Long memberId);

    // idx_measurement_member_created (member_id, created_at DESC) 를 탄다.
    List<FootMeasurement> findTop20ByMemberIdOrderByCreatedAtDesc(Long memberId);
}
