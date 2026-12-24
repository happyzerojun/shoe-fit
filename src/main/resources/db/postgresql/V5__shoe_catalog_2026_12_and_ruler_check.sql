-- 신발 목록을 2026-12-24 기준으로 맞춘다(제조사 한국 공식몰·RunRepeat 대조, docs/신발-DB-대조.md).
-- active: 추천 후보로 쓸지. 후속 모델이 나왔거나 한국에서 안 팔거나 옛 측정법 수치면 false(기록은 남김).
-- kr_status: ON_SALE 한국 공식몰 판매 / CLEARANCE 재고 정리·품절 / NOT_IN_KR 공식몰에 없음 / UNKNOWN 확인 못 함.
ALTER TABLE shoe_model ADD COLUMN active BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE shoe_model ADD COLUMN kr_status VARCHAR(20) NOT NULL DEFAULT 'UNKNOWN';

-- 틀린 값 바로잡기: Cloudmonster 2 는 와이드가 없다(3부터). Vomero 18 가장 넓은 곳 95.6mm.
UPDATE shoe_model SET has_wide = FALSE WHERE brand = 'On' AND name = 'Cloudmonster 2';
UPDATE shoe_model SET widest_mm = 95.6 WHERE brand = 'Nike' AND name = 'Vomero 18';
-- 옛 측정법 수치(Cloudsurfer 7, Invincible 3)는 다른 모델과 비교할 수 없어 추천에서 뺀다.
UPDATE shoe_model SET kr_status = 'ON_SALE', active = TRUE WHERE name = 'Vomero 18';
UPDATE shoe_model SET kr_status = 'ON_SALE', active = TRUE WHERE name = 'Zoom Fly 6';
UPDATE shoe_model SET kr_status = 'ON_SALE', active = TRUE WHERE name = 'Adizero SL2';
UPDATE shoe_model SET kr_status = 'ON_SALE', active = TRUE WHERE name = '880 v15';
UPDATE shoe_model SET kr_status = 'UNKNOWN', active = TRUE WHERE name = 'Bondi 9';
UPDATE shoe_model SET kr_status = 'CLEARANCE', active = FALSE WHERE name = 'Pegasus 41';
UPDATE shoe_model SET kr_status = 'CLEARANCE', active = FALSE WHERE name = 'Structure 25';
UPDATE shoe_model SET kr_status = 'CLEARANCE', active = FALSE WHERE name = 'Invincible 3';
UPDATE shoe_model SET kr_status = 'CLEARANCE', active = FALSE WHERE name = 'Adistar 3';
UPDATE shoe_model SET kr_status = 'ON_SALE', active = FALSE WHERE name = 'Adizero Evo SL';
UPDATE shoe_model SET kr_status = 'NOT_IN_KR', active = FALSE WHERE name = 'Supernova Rise';
UPDATE shoe_model SET kr_status = 'UNKNOWN', active = FALSE WHERE name = 'Cloudmonster 2';
UPDATE shoe_model SET kr_status = 'UNKNOWN', active = FALSE WHERE name = 'Cloudsurfer 7';
UPDATE shoe_model SET kr_status = 'NOT_IN_KR', active = FALSE WHERE name = 'Gel-Cumulus 27';
UPDATE shoe_model SET kr_status = 'NOT_IN_KR', active = FALSE WHERE name = 'GT-2000 13';
UPDATE shoe_model SET kr_status = 'CLEARANCE', active = FALSE WHERE name = 'Gel-Nimbus 27';
UPDATE shoe_model SET kr_status = 'ON_SALE', active = FALSE WHERE name = 'Novablast 5';
UPDATE shoe_model SET kr_status = 'CLEARANCE', active = FALSE WHERE name = 'Gel-Kayano 31';
UPDATE shoe_model SET kr_status = 'NOT_IN_KR', active = FALSE WHERE name = '1080 v14';
UPDATE shoe_model SET kr_status = 'CLEARANCE', active = FALSE WHERE name = '860 v14';
UPDATE shoe_model SET kr_status = 'NOT_IN_KR', active = FALSE WHERE name = 'FuelCell Rebel v4';
UPDATE shoe_model SET kr_status = 'UNKNOWN', active = FALSE WHERE name = 'Ghost 16';
UPDATE shoe_model SET kr_status = 'UNKNOWN', active = FALSE WHERE name = 'Glycerin 22';
UPDATE shoe_model SET kr_status = 'UNKNOWN', active = FALSE WHERE name = 'Adrenaline GTS 24';
UPDATE shoe_model SET kr_status = 'NOT_IN_KR', active = FALSE WHERE name = 'Endorphin Speed 4';
UPDATE shoe_model SET kr_status = 'UNKNOWN', active = FALSE WHERE name = 'Ride 18';
UPDATE shoe_model SET kr_status = 'UNKNOWN', active = FALSE WHERE name = 'Guide 18';
UPDATE shoe_model SET kr_status = 'UNKNOWN', active = FALSE WHERE name = 'Arahi 7';
UPDATE shoe_model SET kr_status = 'UNKNOWN', active = FALSE WHERE name = 'Mach 6';
UPDATE shoe_model SET kr_status = 'UNKNOWN', active = FALSE WHERE name = 'Clifton 10';

-- 후속 모델. 길이 보정: True to size 0, Slightly small -3, Half size small -5 (RunRepeat 사용자 판정).
INSERT INTO shoe_model (brand, name, category, length_bias_mm, toebox_width_mm, widest_mm, has_wide, source_url, updated_at, active, kr_status) VALUES
('Nike', 'Pegasus 42', 'DAILY', 0, 72.3, 96.5, TRUE, 'https://runrepeat.com/nike-pegasus-42', CURRENT_TIMESTAMP, TRUE, 'ON_SALE'),
('Nike', 'Structure 26', 'STABILITY', -3, 71.9, 93.7, TRUE, 'https://www.runrepeat.com/nike-structure-26', CURRENT_TIMESTAMP, TRUE, 'ON_SALE'),
('Adidas', 'Adizero Evo SL 2', 'TEMPO', 0, 72.9, 97.2, FALSE, 'https://runrepeat.com/adidas-adizero-evo-sl-2', CURRENT_TIMESTAMP, TRUE, 'ON_SALE'),
('Adidas', 'Adistar 4', 'CUSHION', 0, 73.8, 95.4, FALSE, 'https://www.runrepeat.com/adidas-adistar-4', CURRENT_TIMESTAMP, TRUE, 'UNKNOWN'),
('Adidas', 'Supernova Rise 2', 'DAILY', 0, 77.7, 98.7, TRUE, 'https://runrepeat.com/adidas-supernova-rise-2', CURRENT_TIMESTAMP, TRUE, 'CLEARANCE'),
('On', 'Cloudmonster 3', 'CUSHION', 0, 71.0, 94.3, TRUE, 'https://www.runrepeat.com/on-cloudmonster-3', CURRENT_TIMESTAMP, TRUE, 'ON_SALE'),
('On', 'Cloudsurfer 2', 'DAILY', -3, 73.5, 93.6, TRUE, 'https://runrepeat.com/on-cloudsurfer-2', CURRENT_TIMESTAMP, TRUE, 'ON_SALE'),
('Asics', 'Gel-Cumulus 28', 'DAILY', 0, 74.4, 94.5, TRUE, 'https://runrepeat.com/asics-gel-cumulus-28', CURRENT_TIMESTAMP, FALSE, 'NOT_IN_KR'),
('Asics', 'GT-2000 15', 'STABILITY', 0, 71.3, 95.9, TRUE, 'https://runrepeat.com/asics-gt-2000-15', CURRENT_TIMESTAMP, TRUE, 'ON_SALE'),
('Asics', 'Gel-Nimbus 28', 'CUSHION', 0, 72.5, 97.6, TRUE, 'https://www.runrepeat.com/asics-gel-nimbus-28', CURRENT_TIMESTAMP, TRUE, 'ON_SALE'),
('Asics', 'Novablast 6', 'DAILY', 0, 71.0, 94.8, TRUE, 'https://www.runrepeat.com/asics-novablast-6', CURRENT_TIMESTAMP, TRUE, 'ON_SALE'),
('Asics', 'Gel-Kayano 33', 'STABILITY', 0, 72.4, 95.9, TRUE, 'https://runrepeat.com/asics-gel-kayano-33', CURRENT_TIMESTAMP, TRUE, 'ON_SALE'),
('New Balance', '1080 v15', 'CUSHION', 0, 73.2, 94.8, TRUE, 'https://runrepeat.com/new-balance-1080-v-15', CURRENT_TIMESTAMP, TRUE, 'ON_SALE'),
('New Balance', '860 v15', 'STABILITY', -5, 75.1, 93.6, TRUE, 'https://runrepeat.com/new-balance-fresh-foam-x-860-v-15', CURRENT_TIMESTAMP, TRUE, 'ON_SALE'),
('New Balance', 'FuelCell Rebel v5', 'TEMPO', 0, 75.0, 96.1, TRUE, 'https://runrepeat.com/new-balance-fuel-cell-rebel-v-5', CURRENT_TIMESTAMP, TRUE, 'ON_SALE'),
('Brooks', 'Ghost 18', 'DAILY', 0, 70.6, 96.0, TRUE, 'https://runrepeat.com/brooks-ghost-18', CURRENT_TIMESTAMP, TRUE, 'UNKNOWN'),
('Brooks', 'Glycerin 23', 'CUSHION', -3, 73.9, 96.1, TRUE, 'https://runrepeat.com/brooks-glycerin-23', CURRENT_TIMESTAMP, TRUE, 'ON_SALE'),
('Brooks', 'Adrenaline GTS 25', 'STABILITY', 0, 72.8, 96.0, TRUE, 'https://runrepeat.com/brooks-adrenaline-gts-25', CURRENT_TIMESTAMP, TRUE, 'ON_SALE'),
('Saucony', 'Endorphin Speed 5', 'TEMPO', -3, 72.9, 93.8, TRUE, 'https://runrepeat.com/saucony-endorphin-speed-5', CURRENT_TIMESTAMP, TRUE, 'ON_SALE'),
('Saucony', 'Guide 19', 'STABILITY', 0, 72.8, 96.2, TRUE, 'https://runrepeat.com/saucony-guide-19', CURRENT_TIMESTAMP, TRUE, 'ON_SALE'),
('Saucony', 'Ride 19', 'DAILY', 0, 72.8, 96.3, TRUE, 'https://runrepeat.com/saucony-ride-19', CURRENT_TIMESTAMP, TRUE, 'UNKNOWN'),
('Hoka', 'Clifton 11', 'DAILY', 0, 70.9, 94.7, TRUE, 'https://runrepeat.com/hoka-clifton-11', CURRENT_TIMESTAMP, TRUE, 'UNKNOWN'),
('Hoka', 'Mach 7', 'TEMPO', -3, 72.9, 92.5, TRUE, 'https://runrepeat.com/hoka-mach-7', CURRENT_TIMESTAMP, TRUE, 'UNKNOWN'),
('Hoka', 'Arahi 9', 'STABILITY', 0, 70.5, 97.0, TRUE, 'https://runrepeat.com/hoka-arahi-9', CURRENT_TIMESTAMP, TRUE, 'UNKNOWN');

-- 베타 테스터가 자로 잰 발 길이. 사진 측정값과 비교해 보정값을 실제 발에 맞추는 데 쓴다.
-- 체험 계정은 몇 시간 뒤 지워지지만 이 표는 길이 두 개뿐(개인정보 없음)이라 남겨 보정 자료로 쓴다. 그래서 FK 를 걸지 않는다.
CREATE TABLE ruler_check (
    id              BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    measurement_id  BIGINT       NOT NULL,
    member_id       BIGINT       NOT NULL,
    ruler_length_mm DECIMAL(4,1) NOT NULL,
    photo_length_mm DECIMAL(4,1) NOT NULL,
    created_at      TIMESTAMP(6) NOT NULL,
    CONSTRAINT uk_ruler_measurement UNIQUE (measurement_id)
);
