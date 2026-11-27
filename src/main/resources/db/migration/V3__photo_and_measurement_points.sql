-- 업로드한 사진의 소유자를 기록해서, 남의 사진 키로 측정을 만드는 것(IDOR)을 막는다.
CREATE TABLE photo (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    member_id     BIGINT       NOT NULL,
    storage_key   VARCHAR(255) NOT NULL,
    content_type  VARCHAR(30)  NOT NULL,
    size_bytes    INT          NOT NULL,
    created_at    DATETIME(6)  NOT NULL,
    expires_at    DATETIME(6)  NOT NULL,
    CONSTRAINT uk_photo_storage_key UNIQUE (storage_key),
    CONSTRAINT fk_photo_member FOREIGN KEY (member_id) REFERENCES member (id)
);
CREATE INDEX idx_photo_expires ON photo (expires_at);

-- 기존 photo_key 는 왼발 사진으로 쓴다.
ALTER TABLE foot_measurement ADD COLUMN right_photo_key VARCHAR(255) NULL;
-- 사용자가 찍은 점 원본. 측정 공식을 고치면 사진 없이도 다시 계산할 수 있다.
ALTER TABLE foot_measurement ADD COLUMN points_json TEXT NULL;
