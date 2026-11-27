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

    public enum Category { DAILY, CUSHION, STABILITY, TEMPO }
}
