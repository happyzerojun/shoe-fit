package com.shoefit.measurement;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "foot_measurement")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class FootMeasurement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "member_id", nullable = false)
    private Long memberId;

    @Column(name = "left_length_mm", nullable = false, precision = 4, scale = 1)
    private BigDecimal leftLengthMm;

    @Column(name = "right_length_mm", nullable = false, precision = 4, scale = 1)
    private BigDecimal rightLengthMm;

    /** 두 발 중 넓은 쪽. 신발은 큰 발에 맞춘다. */
    @Column(name = "ball_width_mm", nullable = false, precision = 4, scale = 1)
    private BigDecimal ballWidthMm;

    @Enumerated(EnumType.STRING)
    @Column(name = "arch_type", nullable = false, length = 10)
    private ArchType archType;

    @Column(name = "photo_key")
    private String leftPhotoKey;

    @Column(name = "right_photo_key")
    private String rightPhotoKey;

    @Column(name = "photo_expires_at")
    private LocalDateTime photoExpiresAt;

    @Column(name = "points_json", columnDefinition = "TEXT")
    private String pointsJson;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    public FootMeasurement(Long memberId, FootSize left, FootSize right, ArchType archType,
                           String leftPhotoKey, String rightPhotoKey, LocalDateTime photoExpiresAt,
                           String pointsJson, LocalDateTime now) {
        this.memberId = memberId;
        this.leftLengthMm = BigDecimal.valueOf(left.lengthMm());
        this.rightLengthMm = BigDecimal.valueOf(right.lengthMm());
        this.ballWidthMm = BigDecimal.valueOf(Math.max(left.ballWidthMm(), right.ballWidthMm()));
        this.archType = archType;
        this.leftPhotoKey = leftPhotoKey;
        this.rightPhotoKey = rightPhotoKey;
        this.photoExpiresAt = photoExpiresAt;
        this.pointsJson = pointsJson;
        this.createdAt = now;
    }

    /** 신발 길이를 고를 때 쓰는 기준: 더 긴 발. */
    public BigDecimal longerLengthMm() {
        return leftLengthMm.max(rightLengthMm);
    }
}
