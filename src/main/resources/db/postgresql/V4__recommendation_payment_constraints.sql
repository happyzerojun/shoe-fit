-- 같은 측정에 추천을 두 번 만들면(동시 요청) 순위가 겹치지 않게 막는다.
ALTER TABLE recommendation ADD CONSTRAINT uk_rec_measurement_rank UNIQUE (measurement_id, rank_no);
-- 대형 발볼(2E) 버전을 권할지 표시.
ALTER TABLE recommendation ADD COLUMN wide_recommended BOOLEAN NOT NULL DEFAULT FALSE;
-- 결제 생성 시각(오래된 READY 정리용).
ALTER TABLE payment ADD COLUMN created_at TIMESTAMP(6) NULL;
ALTER TABLE affiliate_click ADD CONSTRAINT fk_click_rec FOREIGN KEY (recommendation_id) REFERENCES recommendation (id);
