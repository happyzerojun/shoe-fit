package com.shoefit.measurement;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.Arrays;
import java.util.List;

@Entity
@Table(name = "survey_answer")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SurveyAnswer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "measurement_id", nullable = false, unique = true)
    private Long measurementId;

    @Enumerated(EnumType.STRING)
    @Column(name = "shoe_type", nullable = false, length = 20)
    private ShoeType shoeType;

    @Column(name = "usual_size", nullable = false)
    private int usualSize;

    @Column(name = "current_shoe", length = 100)
    private String currentShoe;

    // 검색·집계 대상이 아니라서 별도 테이블 대신 줄바꿈으로 이어 붙인다.
    @Column(columnDefinition = "TEXT")
    private String discomforts;

    @Column(columnDefinition = "TEXT")
    private String pains;

    @Column(name = "weekly_km", length = 20)
    private String weeklyKm;

    public SurveyAnswer(Long measurementId, MeasurementRequest.Survey s) {
        this.measurementId = measurementId;
        this.shoeType = s.shoeType();
        this.usualSize = s.usualSize();
        this.currentShoe = s.currentShoe();
        this.discomforts = join(s.discomforts());
        this.pains = join(s.pains());
        this.weeklyKm = s.weeklyKm();
    }

    public List<String> discomfortList() {
        return split(discomforts);
    }

    public List<String> painList() {
        return split(pains);
    }

    private static String join(List<String> values) {
        return values == null || values.isEmpty() ? null : String.join("\n", values);
    }

    private static List<String> split(String value) {
        return value == null ? List.of() : Arrays.asList(value.split("\n"));
    }
}
