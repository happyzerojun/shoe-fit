package com.shoefit.payment;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "payment")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Payment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "member_id", nullable = false)
    private Long memberId;

    /** UNIQUE: 측정 1건에 결제 1건. 두 번 결제되는 것을 DB 가 막는다. */
    @Column(name = "measurement_id", nullable = false, unique = true)
    private Long measurementId;

    @Column(name = "order_id", nullable = false, unique = true, length = 64)
    private String orderId;

    @Column(nullable = false)
    private int amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private PaymentStatus status;

    @Column(name = "payment_key", length = 200)
    private String paymentKey;

    @Column(name = "approved_at")
    private LocalDateTime approvedAt;

    /** 낙관적 락: 승인 처리가 두 번 겹치면 늦은 쪽이 OptimisticLockException 으로 실패한다. */
    @Version
    private long version;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    public Payment(Long memberId, Long measurementId, String orderId, int amount, LocalDateTime now) {
        this.memberId = memberId;
        this.measurementId = measurementId;
        this.orderId = orderId;
        this.amount = amount;
        this.status = PaymentStatus.READY;
        this.createdAt = now;
    }

    public void approve(String paymentKey, LocalDateTime approvedAt) {
        this.status = PaymentStatus.DONE;
        this.paymentKey = paymentKey;
        this.approvedAt = approvedAt;
    }
}
