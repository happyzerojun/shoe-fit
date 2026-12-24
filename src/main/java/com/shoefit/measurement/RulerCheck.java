package com.shoefit.measurement;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 베타 테스터가 자로 잰 발 길이와, 같은 측정의 사진 측정값(더 긴 발).
 * 실제 발로 잰 정답이 쌓이면 사진 보정값(shoefit.measure.*)을 합성 시험이 아닌 실측으로 다시 맞춘다.
 */
@Entity
@Table(name = "ruler_check")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RulerCheck {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "measurement_id", nullable = false, unique = true)
    private Long measurementId;

    @Column(name = "member_id", nullable = false)
    private Long memberId;

    @Column(name = "ruler_length_mm", nullable = false, precision = 4, scale = 1)
    private BigDecimal rulerLengthMm;

    @Column(name = "photo_length_mm", nullable = false, precision = 4, scale = 1)
    private BigDecimal photoLengthMm;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    public RulerCheck(Long measurementId, Long memberId, BigDecimal rulerLengthMm, BigDecimal photoLengthMm, LocalDateTime createdAt) {
        this.measurementId = measurementId;
        this.memberId = memberId;
        this.rulerLengthMm = rulerLengthMm;
        this.photoLengthMm = photoLengthMm;
        this.createdAt = createdAt;
    }

    public void change(BigDecimal rulerLengthMm, LocalDateTime at) {
        this.rulerLengthMm = rulerLengthMm;
        this.createdAt = at;
    }
}
