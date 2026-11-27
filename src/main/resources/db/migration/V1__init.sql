CREATE TABLE member (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    kakao_id    VARCHAR(64)  NOT NULL,
    nickname    VARCHAR(50)  NOT NULL,
    role        VARCHAR(20)  NOT NULL DEFAULT 'USER',
    created_at  DATETIME(6)  NOT NULL,
    deleted_at  DATETIME(6)  NULL,
    CONSTRAINT uk_member_kakao_id UNIQUE (kakao_id)
);

CREATE TABLE shoe_model (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    brand            VARCHAR(50)  NOT NULL,
    name             VARCHAR(100) NOT NULL,
    category         VARCHAR(20)  NOT NULL,
    length_bias_mm   INT          NOT NULL DEFAULT 0,
    toebox_width_mm  DECIMAL(4,1) NULL,
    widest_mm        DECIMAL(4,1) NULL,
    has_wide         BOOLEAN      NOT NULL DEFAULT FALSE,
    source_url       VARCHAR(255) NULL,
    updated_at       DATETIME(6)  NOT NULL,
    CONSTRAINT uk_shoe_model_brand_name UNIQUE (brand, name)
);
CREATE INDEX idx_shoe_model_toebox ON shoe_model (toebox_width_mm);

CREATE TABLE foot_measurement (
    id                BIGINT AUTO_INCREMENT PRIMARY KEY,
    member_id         BIGINT       NOT NULL,
    left_length_mm    DECIMAL(4,1) NOT NULL,
    right_length_mm   DECIMAL(4,1) NOT NULL,
    ball_width_mm     DECIMAL(4,1) NOT NULL,
    arch_type         VARCHAR(10)  NOT NULL,
    photo_key         VARCHAR(255) NULL,
    photo_expires_at  DATETIME(6)  NULL,
    created_at        DATETIME(6)  NOT NULL,
    CONSTRAINT fk_measurement_member FOREIGN KEY (member_id) REFERENCES member (id)
);
CREATE INDEX idx_measurement_member_created ON foot_measurement (member_id, created_at DESC);
CREATE INDEX idx_measurement_photo_expires ON foot_measurement (photo_expires_at);

CREATE TABLE survey_answer (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    measurement_id  BIGINT       NOT NULL,
    shoe_type       VARCHAR(20)  NOT NULL,
    usual_size      INT          NOT NULL,
    current_shoe    VARCHAR(100) NULL,
    discomforts     TEXT         NULL,
    pains           TEXT         NULL,
    weekly_km       VARCHAR(20)  NULL,
    CONSTRAINT uk_survey_measurement UNIQUE (measurement_id),
    CONSTRAINT fk_survey_measurement FOREIGN KEY (measurement_id) REFERENCES foot_measurement (id)
);

CREATE TABLE recommendation (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    measurement_id  BIGINT       NOT NULL,
    shoe_model_id   BIGINT       NOT NULL,
    size_mm         INT          NOT NULL,
    rank_no         INT          NOT NULL,
    tier            VARCHAR(10)  NOT NULL,
    reason          VARCHAR(255) NOT NULL,
    CONSTRAINT fk_rec_measurement FOREIGN KEY (measurement_id) REFERENCES foot_measurement (id),
    CONSTRAINT fk_rec_shoe FOREIGN KEY (shoe_model_id) REFERENCES shoe_model (id)
);
CREATE INDEX idx_rec_measurement_tier ON recommendation (measurement_id, tier, rank_no);

CREATE TABLE payment (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    member_id       BIGINT       NOT NULL,
    measurement_id  BIGINT       NOT NULL,
    order_id        VARCHAR(64)  NOT NULL,
    amount          INT          NOT NULL,
    status          VARCHAR(10)  NOT NULL,
    payment_key     VARCHAR(200) NULL,
    approved_at     DATETIME(6)  NULL,
    version         BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT uk_payment_order UNIQUE (order_id),
    CONSTRAINT uk_payment_measurement UNIQUE (measurement_id),
    CONSTRAINT fk_payment_member FOREIGN KEY (member_id) REFERENCES member (id),
    CONSTRAINT fk_payment_measurement FOREIGN KEY (measurement_id) REFERENCES foot_measurement (id)
);

CREATE TABLE affiliate_click (
    id                 BIGINT AUTO_INCREMENT PRIMARY KEY,
    recommendation_id  BIGINT      NOT NULL,
    member_id          BIGINT      NULL,
    clicked_at         DATETIME(6) NOT NULL
);
CREATE INDEX idx_click_rec ON affiliate_click (recommendation_id);
CREATE INDEX idx_click_at ON affiliate_click (clicked_at);

CREATE TABLE fit_feedback (
    id                 BIGINT AUTO_INCREMENT PRIMARY KEY,
    recommendation_id  BIGINT      NOT NULL,
    result             VARCHAR(20) NOT NULL,
    created_at         DATETIME(6) NOT NULL,
    CONSTRAINT uk_feedback_rec UNIQUE (recommendation_id),
    CONSTRAINT fk_feedback_rec FOREIGN KEY (recommendation_id) REFERENCES recommendation (id)
);
