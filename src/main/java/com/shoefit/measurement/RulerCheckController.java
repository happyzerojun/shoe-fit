package com.shoefit.measurement;

import com.shoefit.common.BusinessException;
import com.shoefit.common.LoginMember;
import com.shoefit.common.NotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Map;

/**
 * 자로 잰 발 길이 받기. 측정 1건당 1개(다시 보내면 덮어씀), 본인 측정만.
 * 응답으로 사진 측정값과의 차이를 돌려줘 사용자가 바로 볼 수 있게 한다.
 */
@RestController
@RequiredArgsConstructor
public class RulerCheckController {

    private final RulerCheckRepository rulerCheckRepository;
    private final FootMeasurementRepository measurementRepository;
    private final Clock clock;

    public record RulerRequest(Double rulerLengthMm) {}

    @PostMapping("/api/measurements/{id}/ruler")
    @Transactional
    public Map<String, Object> save(@LoginMember Long memberId, @PathVariable Long id, @RequestBody RulerRequest req) {
        Double v = req == null ? null : req.rulerLengthMm();
        if (v == null || !Double.isFinite(v) || v < 180 || v > 330) {
            throw new BusinessException("INVALID_RULER_LENGTH", "자로 잰 발 길이를 180~330mm 사이로 적어 주세요.");
        }
        FootMeasurement m = measurementRepository.findByIdAndMemberId(id, memberId)
                .orElseThrow(() -> new NotFoundException("측정 기록을 찾을 수 없어요."));
        BigDecimal ruler = BigDecimal.valueOf(v).setScale(1, RoundingMode.HALF_UP);
        LocalDateTime now = LocalDateTime.now(clock);
        rulerCheckRepository.findByMeasurementId(id).ifPresentOrElse(
                r -> r.change(ruler, now),
                () -> rulerCheckRepository.save(new RulerCheck(id, memberId, ruler, m.longerLengthMm(), now)));
        double diff = m.longerLengthMm().subtract(ruler).doubleValue();
        return Map.of("photoLengthMm", m.longerLengthMm(), "rulerLengthMm", ruler,
                "differenceMm", Math.round(diff * 10) / 10.0);
    }
}
