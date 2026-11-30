package com.shoefit.recommend;

import com.shoefit.payment.PaymentRepository;
import com.shoefit.payment.PaymentStatus;
import com.shoefit.shoe.ShoeModel;
import com.shoefit.shoe.ShoeModelRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDateTime;

/**
 * 구매 링크. 클릭을 기록한 뒤 쇼핑몰 검색 결과로 보낸다.
 * 제휴(쿠팡 파트너스 등) 가입 전이라 기본은 일반 검색 주소다. 가입 후 shoefit.affiliate.url-template 만 바꾼다.
 * 제휴 링크로 바꾸면 결과 화면에 "파트너스 활동으로 수수료를 받을 수 있음" 문구를 반드시 표시(공정위 추천·보증 심사지침).
 * 유료 추천 링크는 결제 전엔 열리지 않게 해서, 링크만으로 모델명이 새지 않게 한다.
 */
@RestController
@RequiredArgsConstructor
public class AffiliateController {

    private final RecommendationRepository recommendationRepository;
    private final ShoeModelRepository shoeModelRepository;
    private final PaymentRepository paymentRepository;
    private final AffiliateClickRepository clickRepository;
    private final Clock clock;

    @Value("${shoefit.affiliate.url-template:https://www.coupang.com/np/search?q={query}}")
    private String urlTemplate;

    @GetMapping("/r/{recommendationId}")
    public ResponseEntity<Void> go(@PathVariable Long recommendationId) {
        Recommendation rec = recommendationRepository.findById(recommendationId).orElse(null);
        if (rec == null || (rec.getTier() == Tier.PAID && !paid(rec.getMeasurementId()))) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
        ShoeModel model = shoeModelRepository.findById(rec.getShoeModelId()).orElseThrow();
        clickRepository.save(new AffiliateClick(rec.getId(), currentMemberId(), LocalDateTime.now(clock)));

        String query = model.getBrand() + " " + model.getName() + (rec.isWideRecommended() ? " 와이드" : "") + " " + rec.getSizeMm();
        String url = urlTemplate.replace("{query}", URLEncoder.encode(query, StandardCharsets.UTF_8));
        return ResponseEntity.status(HttpStatus.FOUND).header(HttpHeaders.LOCATION, URI.create(url).toString()).build();
    }

    private boolean paid(Long measurementId) {
        return paymentRepository.findByMeasurementId(measurementId)
                .map(p -> p.getStatus() == PaymentStatus.DONE).orElse(false);
    }

    private static Long currentMemberId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof OAuth2User u && u.getAttribute("memberId") instanceof Number n) {
            return n.longValue();
        }
        return null;
    }
}
