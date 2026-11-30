package com.shoefit.recommend;

import com.shoefit.shoe.ShoeModel;

import java.util.List;

public record RecommendationResponse(Long measurementId, boolean paid, List<Item> items, int lockedCount) {

    public record Item(Long id, int rank, String tier, String brand, String name, String category,
                       int sizeMm, boolean wide, String reason, String buyUrl) {
        static Item of(Recommendation r, ShoeModel m) {
            return new Item(r.getId(), r.getRankNo(), r.getTier().name(), m.getBrand(), m.getName(),
                    m.getCategory().name(), r.getSizeMm(), r.isWideRecommended(), r.getReason(), "/r/" + r.getId());
        }
    }
}
