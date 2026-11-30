package com.shoefit.recommend;

import com.shoefit.common.LoginMember;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
public class RecommendationController {

    private final RecommendationService recommendationService;
    private final FitFeedbackService fitFeedbackService;

    @GetMapping("/api/measurements/{id}/recommendations")
    public RecommendationResponse list(@LoginMember Long memberId, @PathVariable Long id) {
        return recommendationService.get(memberId, id);
    }

    @PostMapping("/api/recommendations/{id}/feedback")
    public void feedback(@LoginMember Long memberId, @PathVariable Long id, @RequestBody FeedbackRequest req) {
        fitFeedbackService.save(memberId, id, req.result());
    }

    public record FeedbackRequest(FitResult result) {}
}
