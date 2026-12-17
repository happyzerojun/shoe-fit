package com.shoefit.config;

import com.fasterxml.jackson.core.StreamReadConstraints;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.shoefit.common.FixedWindowRateLimiter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.jackson.Jackson2ObjectMapperBuilderCustomizer;
import org.springframework.boot.autoconfigure.security.SecurityProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;

import java.time.Clock;

/**
 * 남용 방어 필터 등록. 순서: ForwardedHeaderFilter(실제 IP·https) → 본문 크기 제한 → 요청 수 제한 → Spring Security.
 */
@Configuration
public class AbuseProtectionConfig {

    /** JSON(사진 제외) 본문 상한. 측정 요청이 2KB 안팎이라 넉넉하다. */
    static final int MAX_JSON_BYTES = 64 * 1024;

    @Bean
    FilterRegistrationBean<BodySizeLimitFilter> bodySizeLimitFilter() {
        var reg = new FilterRegistrationBean<>(new BodySizeLimitFilter(MAX_JSON_BYTES));
        reg.setOrder(Ordered.HIGHEST_PRECEDENCE + 10);
        return reg;
    }

    /**
     * Jackson 파서 자체 한도(2.16+). 본문 크기 필터를 우회해도 깊게 중첩된 배열이나 긴 문자열로
     * CPU·메모리를 쓰게 할 수 없다. 넘으면 파싱 실패 → 400 BAD_JSON.
     */
    @Bean
    Jackson2ObjectMapperBuilderCustomizer jsonReadLimits() {
        StreamReadConstraints limits = StreamReadConstraints.builder()
                .maxDocumentLength(MAX_JSON_BYTES)
                .maxNestingDepth(20)
                .maxStringLength(4_000)
                .build();
        return builder -> builder.postConfigurer(om -> om.getFactory().setStreamReadConstraints(limits));
    }

    @Bean
    @ConditionalOnProperty(name = "shoefit.rate-limit.enabled", havingValue = "true", matchIfMissing = true)
    FilterRegistrationBean<RateLimitFilter> rateLimitFilter(
            ObjectMapper objectMapper, Clock clock,
            @Value("${shoefit.rate-limit.api-per-minute:120}") int api,
            @Value("${shoefit.rate-limit.writes-per-minute:30}") int writes,
            @Value("${shoefit.rate-limit.auth-per-minute:20}") int auth,
            @Value("${shoefit.rate-limit.anonymous-global-per-minute:300}") int anonymousGlobal,
            @Value("${shoefit.rate-limit.max-keys:20000}") int maxKeys) {
        var filter = new RateLimitFilter(new FixedWindowRateLimiter(maxKeys, clock), objectMapper, api, writes, auth, anonymousGlobal);
        var reg = new FilterRegistrationBean<>(filter);
        reg.setOrder(SecurityProperties.DEFAULT_FILTER_ORDER - 10);
        return reg;
    }
}
