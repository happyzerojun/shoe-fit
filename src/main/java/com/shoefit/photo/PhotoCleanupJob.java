package com.shoefit.photo;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 발 사진은 개인정보라 7일 뒤 지운다. 서버가 1대라는 전제(여러 대면 ShedLock 같은 분산 락 필요). */
@Slf4j
@Component
@RequiredArgsConstructor
public class PhotoCleanupJob {

    private final PhotoService photoService;

    @Scheduled(cron = "0 17 * * * *")
    public void run() {
        int deleted = photoService.deleteExpired();
        if (deleted > 0) log.info("expired photos deleted count={}", deleted);
    }
}
