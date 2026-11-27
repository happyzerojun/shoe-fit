package com.shoefit.measurement;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

/** 사진 위 픽셀 좌표. 업로드한 이미지 기준(화면 표시 크기가 아니라 원본 크기). */
public record ImagePoint(
        @NotNull @DecimalMin("0") @DecimalMax("20000") Double x,
        @NotNull @DecimalMin("0") @DecimalMax("20000") Double y) {
}
