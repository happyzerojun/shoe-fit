package com.shoefit.measurement;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.shoefit.common.BusinessException;
import com.shoefit.common.NotFoundException;
import com.shoefit.common.TooManyRequestsException;
import com.shoefit.photo.Photo;
import com.shoefit.photo.PhotoRepository;
import com.shoefit.photo.PhotoService;
import com.shoefit.recommend.RecommendationService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Service
public class MeasurementService {

    private final FootMeasurer footMeasurer;
    private final FootMeasurementRepository measurementRepository;
    private final SurveyAnswerRepository surveyAnswerRepository;
    private final PhotoRepository photoRepository;
    private final ObjectMapper objectMapper;
    private final Clock clock;
    private final TransactionTemplate transactionTemplate;
    private final RecommendationService recommendationService;
    private final PhotoService photoService;
    private final int maxPerDay;

    public MeasurementService(FootMeasurer footMeasurer, FootMeasurementRepository measurementRepository,
                              SurveyAnswerRepository surveyAnswerRepository, PhotoRepository photoRepository,
                              ObjectMapper objectMapper, Clock clock, TransactionTemplate transactionTemplate,
                              RecommendationService recommendationService, PhotoService photoService,
                              @Value("${shoefit.measurement.max-per-day:20}") int maxPerDay) {
        this.footMeasurer = footMeasurer;
        this.measurementRepository = measurementRepository;
        this.surveyAnswerRepository = surveyAnswerRepository;
        this.photoRepository = photoRepository;
        this.objectMapper = objectMapper;
        this.clock = clock;
        this.transactionTemplate = transactionTemplate;
        this.recommendationService = recommendationService;
        this.photoService = photoService;
        this.maxPerDay = maxPerDay;
    }

    /**
     * 측정과 문진을 한 트랜잭션으로 저장한다. 문진 저장이 실패하면 측정도 롤백돼 "문진 없는 측정"이 남지 않는다.
     * 계산(순수 CPU)은 트랜잭션을 열기 전에 끝내서 커넥션을 오래 잡지 않는다.
     *
     * 사진은 1회용: 측정이 저장되면 같은 트랜잭션에서 사진 행을 지우고, 커밋 뒤 파일을 지운다.
     * 서버는 사진을 읽지 않으므로(점 좌표로만 계산) 측정 뒤에 사진을 남길 이유가 없다.
     * 하루 측정 수는 DB 에서 센다(최근 24시간). 검사와 저장 사이 경합으로 동시 요청 몇 개가 넘을 수 있지만 감수한다.
     */
    public MeasurementResponse create(Long memberId, MeasurementRequest req) {
        if (req.leftPhotoKey().equals(req.rightPhotoKey())) {
            throw new BusinessException("SAME_PHOTO", "왼발과 오른발 사진을 따로 올려 주세요.");
        }
        if (measurementRepository.countByMemberIdAndCreatedAtAfter(memberId, LocalDateTime.now(clock).minusDays(1)) >= maxPerDay) {
            throw new TooManyRequestsException("DAILY_LIMIT", "오늘 측정할 수 있는 횟수를 넘었어요. 내일 다시 시도해 주세요.");
        }
        FootSize left = footMeasurer.measure(req.left());
        FootSize right = footMeasurer.measure(req.right());
        if (Math.abs(left.lengthMm() - right.lengthMm()) > 15) {
            throw new BusinessException("FEET_MISMATCH", "왼발과 오른발 길이 차이가 15mm를 넘어요. 점을 다시 확인해 주세요.");
        }
        String pointsJson = toJson(Map.of("left", req.left(), "right", req.right()));
        // 같은 클래스 안의 @Transactional 메서드 호출은 프록시를 안 거치므로 TransactionTemplate 으로 경계를 연다.
        MeasurementResponse saved = transactionTemplate.execute(status -> save(memberId, req, left, right, pointsJson));
        photoService.deleteFilesQuietly(List.of(req.leftPhotoKey(), req.rightPhotoKey()));
        return saved;
    }

    private MeasurementResponse save(Long memberId, MeasurementRequest req, FootSize left, FootSize right, String pointsJson) {
        Photo leftPhoto = ownedPhoto(req.leftPhotoKey(), memberId);
        Photo rightPhoto = ownedPhoto(req.rightPhotoKey(), memberId);
        // 동시에 같은 사진으로 두 번 측정하면 늦은 쪽은 0행을 지우게 되고, 예외로 롤백된다.
        if (photoRepository.deleteByIdIn(List.of(leftPhoto.getId(), rightPhoto.getId())) != 2) {
            throw new BusinessException("PHOTO_NOT_FOUND", "사진을 다시 올려 주세요.");
        }

        // 사진은 남기지 않으므로 사진 키·만료 시각 칸은 비운다.
        FootMeasurement m = measurementRepository.save(new FootMeasurement(memberId, left, right, req.archType(),
                null, null, null, pointsJson, LocalDateTime.now(clock)));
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
