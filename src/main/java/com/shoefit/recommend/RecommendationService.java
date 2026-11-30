package com.shoefit.recommend;

import com.shoefit.common.NotFoundException;
import com.shoefit.measurement.FootMeasurement;
import com.shoefit.measurement.FootMeasurementRepository;
import com.shoefit.measurement.SurveyAnswer;
import com.shoefit.measurement.SurveyAnswerRepository;
import com.shoefit.payment.PaymentRepository;
import com.shoefit.payment.PaymentStatus;
import com.shoefit.shoe.ShoeModel;
import com.shoefit.shoe.ShoeModelRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class RecommendationService {

    static final int TOTAL = 10;

    private final RecommendationRepository recommendationRepository;
    private final ShoeModelRepository shoeModelRepository;
    private final FootMeasurementRepository measurementRepository;
    private final SurveyAnswerRepository surveyAnswerRepository;
    private final PaymentRepository paymentRepository;

    /**
     * 측정 저장과 같은 트랜잭션에서 부른다(MANDATORY). 추천 생성이 실패하면 측정도 롤백돼
     * "추천 없는 측정"이 남지 않는다. 모델 30개 × 계산이라 수 ms 수준이다.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void generate(FootMeasurement m, SurveyAnswer s) {
        if (recommendationRepository.existsByMeasurementId(m.getId())) return;
        FitInput in = new FitInput(m.longerLengthMm().doubleValue(), m.getBallWidthMm().doubleValue(),
                m.getArchType(), s.getShoeType(), s.getUsualSize(), s.discomfortList());
        List<FitCalculator.Scored> ranked = FitCalculator.rank(in, shoeModelRepository.findAll());
        for (int i = 0; i < Math.min(TOTAL, ranked.size()); i++) {
            FitCalculator.Scored r = ranked.get(i);
            recommendationRepository.save(new Recommendation(m.getId(), r.model().getId(), r.sizeMm(), i + 1,
                    i == 0 ? Tier.FREE : Tier.PAID, r.reason(), r.wide()));
        }
    }

    /** 무료 1개는 항상, 유료 9개는 결제 완료(DONE)일 때만 내용을 보여 준다. */
    @Transactional(readOnly = true)
    public RecommendationResponse get(Long memberId, Long measurementId) {
        measurementRepository.findByIdAndMemberId(measurementId, memberId)
                .orElseThrow(() -> new NotFoundException("측정 기록을 찾을 수 없어요."));
        boolean paid = paymentRepository.findByMeasurementId(measurementId)
                .map(p -> p.getStatus() == PaymentStatus.DONE).orElse(false);

        List<Recommendation> recs = recommendationRepository.findByMeasurementIdOrderByRankNo(measurementId);
        Map<Long, ShoeModel> models = shoeModelRepository.findAllById(recs.stream().map(Recommendation::getShoeModelId).toList())
                .stream().collect(Collectors.toMap(ShoeModel::getId, Function.identity()));   // IN 한 번(N+1 방지)

        List<RecommendationResponse.Item> visible = recs.stream()
                .filter(r -> r.getTier() == Tier.FREE || paid)
                .map(r -> RecommendationResponse.Item.of(r, models.get(r.getShoeModelId())))
                .toList();
        int locked = (int) recs.stream().filter(r -> r.getTier() == Tier.PAID && !paid).count();
        return new RecommendationResponse(measurementId, paid, visible, locked);
    }
}
