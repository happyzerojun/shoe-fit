package com.shoefit.measurement;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface RulerCheckRepository extends JpaRepository<RulerCheck, Long> {
    Optional<RulerCheck> findByMeasurementId(Long measurementId);
}
