package com.shoefit.measurement;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * 한 발 사진에서 사용자가 찍은 점.
 * paperCorners: A4 네 모서리를 한 바퀴 돌며 순서대로(시작 모서리, 방향 무관).
 * heel/toe: 뒤꿈치 끝, 가장 긴 발가락 끝. ballInner/ballOuter: 볼(엄지 뿌리, 새끼 뿌리) 가장 넓은 양 끝.
 */
public record FootPoints(
        @NotNull @Size(min = 4, max = 4) List<@Valid @NotNull ImagePoint> paperCorners,
        @Valid @NotNull ImagePoint heel,
        @Valid @NotNull ImagePoint toe,
        @Valid @NotNull ImagePoint ballInner,
        @Valid @NotNull ImagePoint ballOuter) {
}
