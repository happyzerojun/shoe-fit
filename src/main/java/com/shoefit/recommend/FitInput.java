package com.shoefit.recommend;

import com.shoefit.measurement.ArchType;
import com.shoefit.measurement.ShoeType;

import java.util.List;

/** 추천 계산에 필요한 값만 모은 입력. DB·JPA 와 떨어져 있어 단위 테스트가 쉽다. */
public record FitInput(double footLengthMm, double ballWidthMm, ArchType archType, ShoeType shoeType,
                       int usualSize, List<String> discomforts, String weeklyKm) {

    public FitInput(double footLengthMm, double ballWidthMm, ArchType archType, ShoeType shoeType,
                    int usualSize, List<String> discomforts) {
        this(footLengthMm, ballWidthMm, archType, shoeType, usualSize, discomforts, null);
    }

    /** 주 20km 이상 달리는 사람만 템포화(빠르게 달리는 훈련용)를 앞에 둔다. */
    boolean trainsALot() {
        return "20+".equals(weeklyKm);
    }
}
