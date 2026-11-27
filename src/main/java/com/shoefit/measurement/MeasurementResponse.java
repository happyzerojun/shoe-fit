package com.shoefit.measurement;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record MeasurementResponse(
        Long id,
        BigDecimal leftLengthMm,
        BigDecimal rightLengthMm,
        BigDecimal ballWidthMm,
        String archType,
        SurveyView survey,
        LocalDateTime createdAt) {

    public record SurveyView(String shoeType, int usualSize, String currentShoe,
                             List<String> discomforts, List<String> pains, String weeklyKm) {}

    static MeasurementResponse of(FootMeasurement m, SurveyAnswer s) {
        SurveyView view = s == null ? null : new SurveyView(s.getShoeType().name(), s.getUsualSize(),
                s.getCurrentShoe(), s.discomfortList(), s.painList(), s.getWeeklyKm());
        return new MeasurementResponse(m.getId(), m.getLeftLengthMm(), m.getRightLengthMm(), m.getBallWidthMm(),
                m.getArchType().name(), view, m.getCreatedAt());
    }
}
