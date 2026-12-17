package com.shoefit.photo;

import java.io.IOException;
import java.io.InputStream;
import java.time.Instant;

/** 사진 파일 저장소. 데모는 로컬 디스크, 배포 때 R2(S3 호환) 구현으로 바꾼다. 서버는 사진 내용을 읽지 않는다(읽기 메서드 없음). */
public interface PhotoStorage {
    void save(String key, InputStream in) throws IOException;
    void delete(String key) throws IOException;

    /** 저장소에 남은 쓸 수 있는 바이트. 디스크가 차서 서버 전체가 멈추기 전에 업로드를 거절하는 데 쓴다. */
    long usableSpace() throws IOException;

    /** 수정 시각이 cutoff 보다 오래된 파일을 최대 max 개 지운다(DB 행 없이 남은 고아 파일 정리). 지운 수를 돌려준다. */
    int deleteFilesOlderThan(Instant cutoff, int max) throws IOException;
}
