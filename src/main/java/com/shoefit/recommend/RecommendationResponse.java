package com.shoefit.recommend;

import com.shoefit.shoe.ShoeModel;

import java.util.List;

/**
 * 추천 결과. 근거를 함께 보여 주려고 측정값(더 긴 발 길이·볼 너비)과 평소 사이즈를 싣는다.
 * beta: 베타 기간이라 10개를 모두 무료로 보여 주는 중인지.
 */
public record RecommendationResponse(Long measurementId, boolean paid, boolean beta, List<Item> items, int lockedCount,
                                     double footLengthMm, double ballWidthMm, Integer usualSize) {

    /**
     * altSizeMm: 측정값이 사이즈 경계에 가까우면 함께 신어 볼 옆 사이즈(없으면 null).
     * sizeBasis: 사이즈를 고른 계산(예: "발 263mm + 러닝 여유 5mm → 270mm").
     */
    public record Item(Long id, int rank, String tier, String brand, String name, String category,
                       int sizeMm, Integer altSizeMm, String sizeBasis, boolean wide, String reason, String buyUrl) {
        static Item of(Recommendation r, ShoeModel m, Integer altSizeMm, String sizeBasis) {
            return new Item(r.getId(), r.getRankNo(), r.getTier().name(), m.getBrand(), m.getName(),
                    m.getCategory().name(), r.getSizeMm(), altSizeMm, sizeBasis, r.isWideRecommended(), r.getReason(),
                    "/r/" + r.getId());
        }
    }
}
