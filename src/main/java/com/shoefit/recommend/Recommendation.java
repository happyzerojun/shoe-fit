package com.shoefit.recommend;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "recommendation")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Recommendation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "measurement_id", nullable = false)
    private Long measurementId;

    @Column(name = "shoe_model_id", nullable = false)
    private Long shoeModelId;

    @Column(name = "size_mm", nullable = false)
    private int sizeMm;

    @Column(name = "rank_no", nullable = false)
    private int rankNo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Tier tier;

    @Column(nullable = false)
    private String reason;

    @Column(name = "wide_recommended", nullable = false)
    private boolean wideRecommended;

    public Recommendation(Long measurementId, Long shoeModelId, int sizeMm, int rankNo, Tier tier,
                          String reason, boolean wideRecommended) {
        this.measurementId = measurementId;
        this.shoeModelId = shoeModelId;
        this.sizeMm = sizeMm;
        this.rankNo = rankNo;
        this.tier = tier;
        this.reason = reason.length() > 255 ? reason.substring(0, 255) : reason;
        this.wideRecommended = wideRecommended;
    }
}
