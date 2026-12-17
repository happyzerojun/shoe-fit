package com.shoefit.photo;

import com.shoefit.common.BusinessException;
import com.shoefit.common.FixedWindowRateLimiter;
import com.shoefit.common.ServiceUnavailableException;
import com.shoefit.common.TooManyRequestsException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * 사진 업로드. 파일 → DB 순서로 저장하고, DB 저장이 실패하면 파일을 지운다(보상).
 * 반대 순서(DB 먼저)면 파일 저장 실패 시 "파일 없는 행"이 남아 측정 때 깨진다.
 *
 * 서버는 사진 내용을 읽지 않는다(측정은 사용자가 찍은 점 좌표로만 한다). 그래서 측정에 쓰인 사진은 바로 지우고
 * (MeasurementService), 측정에 안 쓰인 사진만 7일 보관 뒤 지운다.
 *
 * 남용 방지: 회원당 하루 업로드 수 제한(서버 메모리 카운터, 사진 행은 측정 뒤 지워지므로 DB 로 셀 수 없다),
 * 디스크 남은 공간이 기준보다 적으면 업로드를 받지 않는다(디스크가 차서 서버 전체가 멈추는 것 방지).
 */
@Slf4j
@Service
public class PhotoService {

    static final Duration RETENTION = Duration.ofDays(7);
    private static final int BATCH = 100;
    private static final int MAX_BATCHES = 50;
    private static final int ORPHAN_SWEEP_MAX = 5_000;

    private final PhotoStorage storage;
    private final PhotoRepository photoRepository;
    private final Clock clock;
    private final int maxPerDay;
    private final long minFreeBytes;
    private final FixedWindowRateLimiter daily;

    public PhotoService(PhotoStorage storage, PhotoRepository photoRepository, Clock clock,
                        @Value("${shoefit.photo.max-per-day:20}") int maxPerDay,
                        @Value("${shoefit.photo.min-free-mb:200}") long minFreeMb) {
        this.storage = storage;
        this.photoRepository = photoRepository;
        this.clock = clock;
        this.maxPerDay = maxPerDay;
        this.minFreeBytes = minFreeMb * 1024 * 1024;
        this.daily = new FixedWindowRateLimiter(20_000, clock);
    }

    public Photo upload(Long memberId, MultipartFile file) {
        if (file.isEmpty()) throw new BusinessException("EMPTY_FILE", "사진이 비어 있어요.");
        String type = detectImageType(file);
        checkDiskSpace();
        if (!daily.tryAcquire("photo:" + memberId, maxPerDay, Duration.ofDays(1)).allowed()) {
            throw new TooManyRequestsException("DAILY_LIMIT", "오늘 올릴 수 있는 사진 수를 넘었어요. 내일 다시 시도해 주세요.");
        }
        String key = UUID.randomUUID() + "." + type;
        try (InputStream in = file.getInputStream()) {
            storage.save(key, in);
        } catch (IOException e) {
            throw new IllegalStateException("photo save failed", e);
        }
        LocalDateTime now = LocalDateTime.now(clock);
        try {
            return photoRepository.save(new Photo(memberId, key, "image/" + type, (int) file.getSize(), now, now.plus(RETENTION)));
        } catch (RuntimeException e) {
            deleteQuietly(key);
            throw e;
        }
    }

    private void checkDiskSpace() {
        long usable;
        try {
            usable = storage.usableSpace();
        } catch (IOException e) {
            throw new IllegalStateException("disk space check failed", e);
        }
        if (usable < minFreeBytes) {
            log.error("photo upload refused: low disk usable={}MB", usable / 1024 / 1024);
            throw new ServiceUnavailableException("STORAGE_FULL", "지금은 사진을 받을 수 없어요. 잠시 뒤 다시 시도해 주세요.");
        }
    }

    /**
     * 만료 사진 정리. 100장씩 짧은 묶음으로 지우고, 빌 때까지(최대 50묶음) 반복한다.
     * 파일을 먼저 지우고 행을 지운다. 파일 삭제가 실패해도 행은 지운다: 남은 파일은 수정 시각 기준 고아 정리가 치운다
     * (행을 남기면 같은 행을 매번 다시 집어 정리가 앞으로 나아가지 못한다).
     */
    public int deleteExpired() {
        int total = 0;
        for (int i = 0; i < MAX_BATCHES; i++) {
            List<Photo> expired = photoRepository.findByExpiresAtBefore(LocalDateTime.now(clock), PageRequest.of(0, BATCH));
            if (expired.isEmpty()) break;
            for (Photo photo : expired) {
                deleteQuietly(photo.getStorageKey());
            }
            photoRepository.deleteAllInBatch(expired);
            total += expired.size();
            if (expired.size() < BATCH) break;
        }
        return total;
    }

    /** 보관 기간보다 오래된 파일은 DB 행이 있든 없든 지운다(DB 저장 실패, 파일 삭제 실패, 쓰다 만 .part 파일). */
    public int deleteOrphanFiles() {
        try {
            return storage.deleteFilesOlderThan(clock.instant().minus(RETENTION), ORPHAN_SWEEP_MAX);
        } catch (IOException e) {
            log.warn("orphan photo sweep failed", e);
            return 0;
        }
    }

    /** 측정이 커밋된 뒤 그 측정에 쓴 사진 파일을 지운다. 실패하면 고아 정리가 나중에 치운다. */
    public void deleteFilesQuietly(Collection<String> keys) {
        keys.forEach(this::deleteQuietly);
    }

    // Content-Type 헤더는 클라이언트가 마음대로 보내므로 파일 앞 바이트(매직 넘버)로 판별한다.
    private static String detectImageType(MultipartFile file) {
        byte[] h = new byte[12];
        int n;
        try (InputStream in = file.getInputStream()) {
            n = in.readNBytes(h, 0, h.length);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        if (n >= 3 && (h[0] & 0xFF) == 0xFF && (h[1] & 0xFF) == 0xD8 && (h[2] & 0xFF) == 0xFF) return "jpeg";
        if (n >= 8 && (h[0] & 0xFF) == 0x89 && h[1] == 'P' && h[2] == 'N' && h[3] == 'G') return "png";
        if (n >= 12 && h[0] == 'R' && h[1] == 'I' && h[2] == 'F' && h[3] == 'F'
                && h[8] == 'W' && h[9] == 'E' && h[10] == 'B' && h[11] == 'P') return "webp";
        throw new BusinessException("UNSUPPORTED_IMAGE", "JPG, PNG, WEBP 사진만 올릴 수 있어요.");
    }

    private void deleteQuietly(String key) {
        try {
            storage.delete(key);
        } catch (IOException | RuntimeException e) {
            log.warn("photo file delete failed key={}", key, e);
        }
    }
}
