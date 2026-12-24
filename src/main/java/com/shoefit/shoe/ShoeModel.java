package com.shoefit.shoe;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "shoe_model")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ShoeModel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 50)
    private String brand;

    @Column(nullable = false, length = 100)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Category category;

    /** 음수면 작게 나옴(사이즈 올려야 함), 양수면 크게 나옴. */
    @Column(name = "length_bias_mm", nullable = false)
    private int lengthBiasMm;

    @Column(name = "toebox_width_mm", precision = 4, scale = 1)
    private BigDecimal toeboxWidthMm;

    @Column(name = "widest_mm", precision = 4, scale = 1)
    private BigDecimal widestMm;

    @Column(name = "has_wide", nullable = false)
    private boolean hasWide;

    @Column(name = "source_url")
    private String sourceUrl;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    /** 추천 후보로 쓸지. 후속 모델이 나왔거나 한국 공식몰에 없거나 옛 측정법 수치면 false(기록은 남김). */
    @Column(nullable = false)
    private boolean active = true;

    /** 한국 공식몰 판매 상태(2026-12-24 대조). */
    @Enumerated(EnumType.STRING)
    @Column(name = "kr_status", nullable = false, length = 20)
    private KrStatus krStatus = KrStatus.UNKNOWN;

    public enum KrStatus { ON_SALE, CLEARANCE, NOT_IN_KR, UNKNOWN }

    public enum Category { DAILY, CUSHION, STABILITY, TEMPO }
}
