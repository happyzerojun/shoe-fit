package com.shoefit.photo;

import com.shoefit.common.BusinessException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * 사진 업로드. 파일 → DB 순서로 저장하고, DB 저장이 실패하면 파일을 지운다(보상).
 * 반대 순서(DB 먼저)면 파일 저장 실패 시 "파일 없는 행"이 남아 측정 때 깨진다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PhotoService {

    static final Duration RETENTION = Duration.ofDays(7);

    private final PhotoStorage storage;
    private final PhotoRepository photoRepository;
    private final Clock clock;

    public Photo upload(Long memberId, MultipartFile file) {
        if (file.isEmpty()) throw new BusinessException("EMPTY_FILE", "사진이 비어 있어요.");
        String type = detectImageType(file);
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

    /** 만료 사진 정리. 한 번에 100장씩만 지워서 긴 트랜잭션·락을 피한다. */
    public int deleteExpired() {
        List<Photo> expired = photoRepository.findByExpiresAtBefore(LocalDateTime.now(clock), PageRequest.of(0, 100));
        for (Photo photo : expired) {
            deleteQuietly(photo.getStorageKey());
            photoRepository.delete(photo);
        }
        return expired.size();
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
        } catch (IOException e) {
            log.warn("photo file delete failed key={}", key, e);
        }
    }
}
