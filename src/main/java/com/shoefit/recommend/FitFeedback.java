package com.shoefit.recommend;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "fit_feedback")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class FitFeedback {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "recommendation_id", nullable = false, unique = true)
    private Long recommendationId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private FitResult result;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    public FitFeedback(Long recommendationId, FitResult result, LocalDateTime now) {
        this.recommendationId = recommendationId;
        this.result = result;
        this.createdAt = now;
    }

    public void change(FitResult result) {
        this.result = result;
    }
}
