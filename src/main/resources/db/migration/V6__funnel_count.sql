-- 추천을 보고 정말 사려는 사람이 있는지 보려고, 날짜와 들어온 곳별 합계만 세는 표.
-- 체험 기록은 6시간 뒤 지워져 구매 링크 클릭도 함께 사라진다. 그래서 숫자만 따로 남긴다.
-- 사람을 가리키는 값은 두지 않는다: IP, 기기, 계정, 측정 번호, 누른 시각 모두 없다.
CREATE TABLE funnel_count (
    counted_on  DATE        NOT NULL,
    channel     VARCHAR(20) NOT NULL,
    step        VARCHAR(10) NOT NULL,
    total       BIGINT      NOT NULL,
    PRIMARY KEY (counted_on, channel, step)
);
