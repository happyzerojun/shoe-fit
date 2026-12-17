package com.shoefit.member;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 오래된 게스트 체험 계정과 그 기록을 매시 지운다. 게스트 로그인이 켜진 서버에서만 돈다. */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "shoefit.guest-login.enabled", havingValue = "true")
public class GuestCleanupJob {

    private final GuestAccountService guestAccountService;

    @Scheduled(cron = "0 37 * * * *")
    public void run() {
        int deleted = guestAccountService.purgeExpired();
        if (deleted > 0) log.info("expired guests deleted count={}", deleted);
    }
}
