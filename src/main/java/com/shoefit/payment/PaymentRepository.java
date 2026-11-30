package com.shoefit.payment;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, Long> {
    Optional<Payment> findByMeasurementId(Long measurementId);

    Optional<Payment> findByOrderIdAndMemberId(String orderId, Long memberId);
}
