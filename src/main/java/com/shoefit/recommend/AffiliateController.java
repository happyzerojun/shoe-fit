package com.shoefit.recommend;

import com.shoefit.common.LoginMember;
import com.shoefit.funnel.FunnelCounts;
import com.shoefit.measurement.FootMeasurementRepository;
import com.shoefit.payment.PaymentRepository;
import com.shoefit.payment.PaymentStatus;
import com.shoefit.shoe.ShoeModel;
import com.shoefit.shoe.ShoeModelRepository;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;

/**
 * 구매 링크. 클릭을 기록한 뒤 쇼핑몰 검색 결과로 보낸다.
 * 제휴(쿠팡 파트너스 등) 가입 전이라 기본은 일반 검색 주소다. 가입 후 shoefit.affiliate.url-template 만 바꾼다.
 * 제휴 링크로 바꾸는 날 result.html 의 "수수료를 받지 않아요" 문구를 "이 링크로 사면 수수료를 받아요"로 함께 바꾼다
 * (공정위 추천·보증 심사지침). "받을 수 있음" 같은 흐린 말은 쓰지 않는다.
 * 유료 추천 링크는 결제 전엔 열리지 않게 해서, 링크만으로 모델명이 새지 않게 한다.
 *
 * 로그인한 본인의 추천만 연다. 예전엔 누구나 id 를 1부터 넣어 가며 남의 추천(모델명·사이즈)을 보고
 * 클릭 기록을 무한히 쌓을 수 있었다(메모리 DB 가 차서 서버가 죽는 길). 클릭은 같은 회원·추천당 10분에 1건만 남긴다.
 */
@RestController
@RequiredArgsConstructor
public class AffiliateController {

    static final Duration CLICK_DEDUP_WINDOW = Duration.ofMinutes(10);

    private final RecommendationRepository recommendationRepository;
    private final FootMeasurementRepository measurementRepository;
    private final ShoeModelRepository shoeModelRepository;
    private final PaymentRepository paymentRepository;
    private final AffiliateClickRepository clickRepository;
    private final Clock clock;
    private final FunnelCounts funnelCounts;

    @Value("${shoefit.affiliate.url-template:https://www.coupang.com/np/search?q={query}}")
    private String urlTemplate;

    /** 베타 동안에는 10개를 모두 보여 주므로 구매 링크도 모두 연다. 안 그러면 2~10순위 버튼이 404 로 막힌다. */
    @Value("${shoefit.beta.all-free:false}")
    private boolean betaAllFree;

    @GetMapping("/r/{recommendationId}")
    public ResponseEntity<Void> go(@LoginMember Long memberId, @PathVariable Long recommendationId, HttpServletRequest http) {
        Recommendation rec = recommendationRepository.findById(recommendationId).orElse(null);
        // 없는 추천, 남의 추천, 결제 전 유료 추천을 모두 같은 404 로 돌려 존재 여부가 새지 않게 한다.
        if (rec == null
                || measurementRepository.findByIdAndMemberId(rec.getMeasurementId(), memberId).isEmpty()
                || (rec.getTier() == Tier.PAID && !betaAllFree && !paid(rec.getMeasurementId()))) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
        ShoeModel model = shoeModelRepository.findById(rec.getShoeModelId()).orElseThrow();
        LocalDateTime now = LocalDateTime.now(clock);
        // 동시에 두 번 눌리면 2건이 남을 수 있지만(검사→저장 사이 경합), 집계용이라 감수한다.
        if (!clickRepository.existsByRecommendationIdAndMemberIdAndClickedAtAfter(rec.getId(), memberId, now.minus(CLICK_DEDUP_WINDOW))) {
            clickRepository.save(new AffiliateClick(rec.getId(), memberId, now));
        }

        funnelCounts.once(http.getSession(false), FunnelCounts.Step.BUY);

        String query = model.getBrand() + " " + model.getName() + (rec.isWideRecommended() ? " 와이드" : "") + " " + rec.getSizeMm();
        String url = urlTemplate.replace("{query}", URLEncoder.encode(query, StandardCharsets.UTF_8));
        return ResponseEntity.status(HttpStatus.FOUND).header(HttpHeaders.LOCATION, URI.create(url).toString()).build();
    }

    private boolean paid(Long measurementId) {
        return paymentRepository.findByMeasurementId(measurementId)
                .map(p -> p.getStatus() == PaymentStatus.DONE).orElse(false);
    }
}
