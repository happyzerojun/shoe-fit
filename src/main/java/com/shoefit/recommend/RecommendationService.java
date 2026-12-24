package com.shoefit.recommend;

import com.shoefit.common.NotFoundException;
import com.shoefit.measurement.FootMeasurement;
import com.shoefit.measurement.FootMeasurementRepository;
import com.shoefit.measurement.SurveyAnswer;
import com.shoefit.measurement.SurveyAnswerRepository;
import com.shoefit.measurement.ShoeType;
import com.shoefit.payment.PaymentRepository;
import com.shoefit.payment.PaymentStatus;
import com.shoefit.shoe.ShoeModel;
import com.shoefit.shoe.ShoeModelRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class RecommendationService {

    static final int TOTAL = 10;

    private final RecommendationRepository recommendationRepository;
    private final ShoeModelRepository shoeModelRepository;
    private final FootMeasurementRepository measurementRepository;
    private final SurveyAnswerRepository surveyAnswerRepository;
    private final PaymentRepository paymentRepository;
    private final boolean betaAllFree;

    public RecommendationService(RecommendationRepository recommendationRepository, ShoeModelRepository shoeModelRepository,
                                 FootMeasurementRepository measurementRepository, SurveyAnswerRepository surveyAnswerRepository,
                                 PaymentRepository paymentRepository,
                                 @Value("${shoefit.beta.all-free:false}") boolean betaAllFree) {
        this.recommendationRepository = recommendationRepository;
        this.shoeModelRepository = shoeModelRepository;
        this.measurementRepository = measurementRepository;
        this.surveyAnswerRepository = surveyAnswerRepository;
        this.paymentRepository = paymentRepository;
        this.betaAllFree = betaAllFree;
    }

    /**
     * 측정 저장과 같은 트랜잭션에서 부른다(MANDATORY). 추천 생성이 실패하면 측정도 롤백돼
     * "추천 없는 측정"이 남지 않는다. 모델 30개 × 계산이라 수 ms 수준이다.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void generate(FootMeasurement m, SurveyAnswer s) {
        if (recommendationRepository.existsByMeasurementId(m.getId())) return;
        FitInput in = toInput(m, s);
        List<FitCalculator.Scored> ranked = FitCalculator.rank(in, shoeModelRepository.findByActiveTrue());
        for (int i = 0; i < Math.min(TOTAL, ranked.size()); i++) {
            FitCalculator.Scored r = ranked.get(i);
            recommendationRepository.save(new Recommendation(m.getId(), r.model().getId(), r.sizeMm(), i + 1,
                    i == 0 ? Tier.FREE : Tier.PAID, r.reason(), r.wide()));
        }
    }

    /** 무료 1개는 항상, 유료 9개는 결제 완료(DONE)일 때만 내용을 보여 준다. 베타 기간에는 10개 모두 보여 준다. */
    @Transactional(readOnly = true)
    public RecommendationResponse get(Long memberId, Long measurementId) {
        FootMeasurement m = measurementRepository.findByIdAndMemberId(measurementId, memberId)
                .orElseThrow(() -> new NotFoundException("측정 기록을 찾을 수 없어요."));
        SurveyAnswer s = surveyAnswerRepository.findByMeasurementId(measurementId).orElse(null);
        boolean paid = paymentRepository.findByMeasurementId(measurementId)
                .map(p -> p.getStatus() == PaymentStatus.DONE).orElse(false);
        boolean open = paid || betaAllFree;

        List<Recommendation> recs = recommendationRepository.findByMeasurementIdOrderByRankNo(measurementId);
        Map<Long, ShoeModel> models = shoeModelRepository.findAllById(recs.stream().map(Recommendation::getShoeModelId).toList())
                .stream().collect(Collectors.toMap(ShoeModel::getId, Function.identity()));   // IN 한 번(N+1 방지)

        double length = m.longerLengthMm().doubleValue();
        ShoeType type = s == null ? ShoeType.RUNNING : s.getShoeType();
        List<RecommendationResponse.Item> visible = recs.stream()
                .filter(r -> r.getTier() == Tier.FREE || open)
                .map(r -> {
                    ShoeModel model = models.get(r.getShoeModelId());
                    Integer alt = FitCalculator.altSizeFor(length, type, model.getLengthBiasMm(), FitCalculator.BOUNDARY_MARGIN_MM);
                    return RecommendationResponse.Item.of(r, model, alt, FitCalculator.sizeBasis(length, type, model.getLengthBiasMm()));
                })
                .toList();
        int locked = (int) recs.stream().filter(r -> r.getTier() == Tier.PAID && !open).count();
        return new RecommendationResponse(measurementId, paid, betaAllFree, visible, locked,
                length, m.getBallWidthMm().doubleValue(), s == null ? null : s.getUsualSize());
    }

    private static FitInput toInput(FootMeasurement m, SurveyAnswer s) {
        return new FitInput(m.longerLengthMm().doubleValue(), m.getBallWidthMm().doubleValue(),
                m.getArchType(), s.getShoeType(), s.getUsualSize(), s.discomfortList(), s.getWeeklyKm());
    }
}
