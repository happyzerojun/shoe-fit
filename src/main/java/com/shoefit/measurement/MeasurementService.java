package com.shoefit.measurement;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.shoefit.common.BusinessException;
import com.shoefit.common.NotFoundException;
import com.shoefit.photo.Photo;
import com.shoefit.photo.PhotoRepository;
import com.shoefit.recommend.RecommendationService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class MeasurementService {

    private final FootMeasurer footMeasurer;
    private final FootMeasurementRepository measurementRepository;
    private final SurveyAnswerRepository surveyAnswerRepository;
    private final PhotoRepository photoRepository;
    private final ObjectMapper objectMapper;
    private final Clock clock;
    private final TransactionTemplate transactionTemplate;
    private final RecommendationService recommendationService;

    /**
     * 측정과 문진을 한 트랜잭션으로 저장한다. 문진 저장이 실패하면 측정도 롤백돼 "문진 없는 측정"이 남지 않는다.
     * 계산(순수 CPU)은 트랜잭션을 열기 전에 끝내서 커넥션을 오래 잡지 않는다.
     */
    public MeasurementResponse create(Long memberId, MeasurementRequest req) {
        FootSize left = footMeasurer.measure(req.left());
        FootSize right = footMeasurer.measure(req.right());
        if (Math.abs(left.lengthMm() - right.lengthMm()) > 15) {
            throw new BusinessException("FEET_MISMATCH", "왼발과 오른발 길이 차이가 15mm를 넘어요. 점을 다시 확인해 주세요.");
        }
        String pointsJson = toJson(Map.of("left", req.left(), "right", req.right()));
        // 같은 클래스 안의 @Transactional 메서드 호출은 프록시를 안 거치므로 TransactionTemplate 으로 경계를 연다.
        return transactionTemplate.execute(status -> save(memberId, req, left, right, pointsJson));
    }

    private MeasurementResponse save(Long memberId, MeasurementRequest req, FootSize left, FootSize right, String pointsJson) {
        Photo leftPhoto = ownedPhoto(req.leftPhotoKey(), memberId);
        Photo rightPhoto = ownedPhoto(req.rightPhotoKey(), memberId);
        LocalDateTime expires = leftPhoto.getExpiresAt().isBefore(rightPhoto.getExpiresAt())
                ? leftPhoto.getExpiresAt() : rightPhoto.getExpiresAt();

        FootMeasurement m = measurementRepository.save(new FootMeasurement(memberId, left, right, req.archType(),
                leftPhoto.getStorageKey(), rightPhoto.getStorageKey(), expires, pointsJson, LocalDateTime.now(clock)));
        SurveyAnswer s = surveyAnswerRepository.save(new SurveyAnswer(m.getId(), req.survey()));
        recommendationService.generate(m, s);   // 같은 트랜잭션: 추천 생성이 실패하면 측정도 롤백
        return MeasurementResponse.of(m, s);
    }

    @Transactional(readOnly = true)
    public MeasurementResponse get(Long memberId, Long id) {
        FootMeasurement m = measurementRepository.findByIdAndMemberId(id, memberId)
                .orElseThrow(() -> new NotFoundException("측정 기록을 찾을 수 없어요."));
        return MeasurementResponse.of(m, surveyAnswerRepository.findByMeasurementId(id).orElse(null));
    }

    @Transactional(readOnly = true)
    public List<MeasurementResponse> listMine(Long memberId) {
        // 목록에는 문진을 싣지 않는다(측정 N건마다 문진 조회가 붙는 N+1 방지).
        return measurementRepository.findTop20ByMemberIdOrderByCreatedAtDesc(memberId).stream()
                .map(m -> MeasurementResponse.of(m, null))
                .toList();
    }

    // 남의 사진 키를 넣어도 "없음"과 같은 응답을 준다.
    private Photo ownedPhoto(String key, Long memberId) {
        return photoRepository.findByStorageKeyAndMemberId(key, memberId)
                .orElseThrow(() -> new BusinessException("PHOTO_NOT_FOUND", "사진을 다시 올려 주세요."));
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }
}
