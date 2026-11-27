package com.shoefit.photo;

import java.io.IOException;
import java.io.InputStream;

/** 사진 파일 저장소. 데모는 로컬 디스크, 배포 때 R2(S3 호환) 구현으로 바꾼다. */
public interface PhotoStorage {
    void save(String key, InputStream in) throws IOException;
    void delete(String key) throws IOException;
}
