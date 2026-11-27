package com.shoefit.measurement;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.util.List;

public record MeasurementRequest(
        @NotBlank @Size(max = 100) String leftPhotoKey,
        @NotBlank @Size(max = 100) String rightPhotoKey,
        @Valid @NotNull FootPoints left,
        @Valid @NotNull FootPoints right,
        @NotNull ArchType archType,
        @Valid @NotNull Survey survey) {

    public record Survey(
            @NotNull ShoeType shoeType,
            /** 평소 신는 사이즈(mm). 국내 표기 220~310. */
            @NotNull @Min(200) @Max(320) Integer usualSize,
            @Size(max = 100) String currentShoe,
            @Size(max = 10) List<@Size(max = 30) String> discomforts,
            @Size(max = 10) List<@Size(max = 30) String> pains,
            @Size(max = 20) String weeklyKm) {
    }
}
