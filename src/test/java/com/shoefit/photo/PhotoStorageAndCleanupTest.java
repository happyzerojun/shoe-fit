package com.shoefit.photo;

import com.shoefit.common.ServiceUnavailableException;
import com.shoefit.member.MemberService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.SequenceInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

@SpringBootTest
class PhotoStorageAndCleanupTest {

    static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 0x10, 'J', 'F', 'I', 'F', 0, 1};

    @Autowired PhotoService photoService;
    @Autowired PhotoRepository photoRepository;
    @Autowired MemberService memberService;

    @TempDir Path dir;

    @Test
    void 쓰다가_실패하면_반쯤_쓴_파일을_남기지_않는다() throws IOException {
        var storage = new LocalPhotoStorage(dir.toString());
        InputStream broken = new SequenceInputStream(new ByteArrayInputStream(new byte[1024]), new InputStream() {
            @Override public int read() throws IOException { throw new IOException("network cut"); }
        });
        assertThatThrownBy(() -> storage.save("a.jpeg", broken)).isInstanceOf(IOException.class);
        try (var files = Files.list(dir)) {
            assertThat(files).isEmpty();
        }
    }

    @Test
    void 보관_기간보다_오래된_고아_파일만_수정_시각으로_지운다() throws IOException {
        var storage = new LocalPhotoStorage(dir.toString());
        Path old = Files.write(dir.resolve("old.jpeg"), JPEG);
        Path fresh = Files.write(dir.resolve("fresh.jpeg"), JPEG);
        Files.setLastModifiedTime(old, FileTime.from(Instant.now().minus(Duration.ofDays(8))));

        assertThat(storage.deleteFilesOlderThan(Instant.now().minus(Duration.ofDays(7)), 100)).isEqualTo(1);
        assertThat(Files.exists(old)).isFalse();
        assertThat(Files.exists(fresh)).isTrue();
    }

    @Test
    void 디스크_남은_공간이_기준보다_적으면_업로드를_거절한다() {
        PhotoStorage full = new PhotoStorage() {
            public void save(String key, InputStream in) { throw new AssertionError("저장하면 안 됨"); }
            public void delete(String key) {}
            public long usableSpace() { return 50L * 1024 * 1024; }
            public int deleteFilesOlderThan(Instant cutoff, int max) { return 0; }
        };
        var service = new PhotoService(full, mock(PhotoRepository.class), Clock.systemUTC(), 20, 200);
        assertThatThrownBy(() -> service.upload(1L, new MockMultipartFile("file", "f.jpg", "image/jpeg", JPEG)))
                .isInstanceOf(ServiceUnavailableException.class);
    }

    @Test
    void 만료_사진이_한_묶음보다_많아도_한_번에_모두_지운다() {
        Long memberId = memberService.loginWithKakao("kakao-photo-cleanup", "정리").getId();
        LocalDateTime past = LocalDateTime.now().minusDays(10);
        List<Photo> rows = new ArrayList<>();
        for (int i = 0; i < 250; i++) {
            rows.add(new Photo(memberId, "expired-" + i + ".jpeg", "image/jpeg", 10, past, past.plusDays(7)));
        }
        photoRepository.saveAll(rows);

        assertThat(photoService.deleteExpired()).isGreaterThanOrEqualTo(250);
        assertThat(photoRepository.findByExpiresAtBefore(LocalDateTime.now(), org.springframework.data.domain.Pageable.unpaged())).isEmpty();
    }
}
