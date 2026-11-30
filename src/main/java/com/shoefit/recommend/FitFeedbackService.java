package com.shoefit.recommend;

import com.shoefit.common.BusinessException;
import com.shoefit.common.NotFoundException;
import com.shoefit.measurement.FootMeasurementRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class FitFeedbackService {

    private final FitFeedbackRepository feedbackRepository;
    private final RecommendationRepository recommendationRepository;
    private final FootMeasurementRepository measurementRepository;
    private final Clock clock;

    /** 추천 1건당 후기 1개(UNIQUE). 다시 보내면 덮어쓴다. 본인 측정의 추천만 가능. */
    @Transactional
    public void save(Long memberId, Long recommendationId, FitResult result) {
        if (result == null) throw new BusinessException("INVALID_INPUT", "착화감을 골라 주세요.");
        Recommendation rec = recommendationRepository.findById(recommendationId)
                .orElseThrow(() -> new NotFoundException("추천을 찾을 수 없어요."));
        measurementRepository.findByIdAndMemberId(rec.getMeasurementId(), memberId)
                .orElseThrow(() -> new NotFoundException("추천을 찾을 수 없어요."));
        feedbackRepository.findByRecommendationId(recommendationId)
                .ifPresentOrElse(f -> f.change(result),
                        () -> feedbackRepository.save(new FitFeedback(recommendationId, result, LocalDateTime.now(clock))));
    }
}
