package com.shoefit.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.shoefit.common.FixedWindowRateLimiter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.security.SecurityProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/** 남용 방어 필터 등록. 순서: ForwardedHeaderFilter(실제 IP·https) → 요청 수 제한 → Spring Security. */
@Configuration
public class AbuseProtectionConfig {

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
