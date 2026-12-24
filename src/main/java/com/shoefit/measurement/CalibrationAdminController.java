package com.shoefit.measurement;

import com.shoefit.recommend.FitFeedback;
import com.shoefit.recommend.FitFeedbackRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 보정 자료 요약(관리자만, SecurityConfig 의 /admin/**). 사진 측정 − 자로 잰 길이의 평균·표준편차·95% 절댓값과
 * 착화 후기(작아요·맞아요·커요) 개수를 본다. 평균이 0 에서 멀면 shoefit.measure.length-correction-mm 를 그만큼 옮긴다.
 */
@RestController
@RequiredArgsConstructor
public class CalibrationAdminController {

    private final RulerCheckRepository rulerCheckRepository;
    private final FitFeedbackRepository feedbackRepository;

    @GetMapping("/admin/calibration")
    public Map<String, Object> summary() {
        List<Double> diffs = rulerCheckRepository.findAll().stream()
                .map(r -> r.getPhotoLengthMm().subtract(r.getRulerLengthMm()).doubleValue())
                .sorted(Comparator.comparingDouble(Math::abs)).toList();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("rulerCount", diffs.size());
        if (!diffs.isEmpty()) {
            double mean = diffs.stream().mapToDouble(d -> d).average().orElse(0);
            double sd = Math.sqrt(diffs.stream().mapToDouble(d -> (d - mean) * (d - mean)).sum() / Math.max(1, diffs.size() - 1));
            double p95 = Math.abs(diffs.get((int) Math.min(diffs.size() - 1, Math.ceil(diffs.size() * 0.95) - 1)));
            out.put("meanDiffMm", round(mean));
            out.put("sdMm", round(sd));
            out.put("abs95Mm", round(p95));
        }
        out.put("fitFeedback", feedbackRepository.findAll().stream()
                .collect(Collectors.groupingBy(f -> f.getResult().name(), TreeMap::new, Collectors.counting())));
        return out;
    }

    private static double round(double v) { return Math.round(v * 10) / 10.0; }
}
