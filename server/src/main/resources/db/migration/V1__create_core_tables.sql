-- 시각은 모두 플래너 날짜(새벽 3시 시작)와 그날 새벽 3시부터 지난 분(0~1440)으로 저장한다.

CREATE TABLE member (
    id                  BIGINT       NOT NULL AUTO_INCREMENT,
    email               VARCHAR(255) NULL,
    name                VARCHAR(50)  NOT NULL,
    time_zone           VARCHAR(50)  NOT NULL DEFAULT 'Asia/Seoul',
    sleep_start_minute  SMALLINT     NOT NULL DEFAULT 1260,
    sleep_end_minute    SMALLINT     NOT NULL DEFAULT 240,
    week_start_day      TINYINT      NOT NULL DEFAULT 1 COMMENT '1=월요일, 7=일요일',
    created_at          DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT ck_member_week_start CHECK (week_start_day BETWEEN 1 AND 7)
);

CREATE TABLE login_identity (
    id             BIGINT       NOT NULL AUTO_INCREMENT,
    member_id      BIGINT       NOT NULL,
    provider       VARCHAR(20)  NOT NULL COMMENT 'GOOGLE, APPLE, EMAIL',
    subject        VARCHAR(255) NOT NULL COMMENT '외부 계정 식별자 또는 이메일',
    password_hash  VARCHAR(255) NULL COMMENT 'EMAIL에만 사용',
    verified_at    DATETIME(6)  NULL,
    created_at     DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_login_identity_provider_subject UNIQUE (provider, subject),
    CONSTRAINT uk_login_identity_member_provider UNIQUE (member_id, provider),
    CONSTRAINT fk_login_identity_member FOREIGN KEY (member_id) REFERENCES member (id) ON DELETE CASCADE
);

CREATE TABLE category (
    id          BIGINT      NOT NULL AUTO_INCREMENT,
    member_id   BIGINT      NOT NULL,
    name        VARCHAR(20) NOT NULL,
    color       CHAR(7)     NOT NULL,
    sort_order  INT         NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT uk_category_member_name UNIQUE (member_id, name),
    CONSTRAINT fk_category_member FOREIGN KEY (member_id) REFERENCES member (id) ON DELETE CASCADE
);

CREATE TABLE todo (
    id                 BIGINT       NOT NULL AUTO_INCREMENT,
    member_id          BIGINT       NOT NULL,
    category_id        BIGINT       NULL,
    title              VARCHAR(100) NOT NULL,
    week_start_date    DATE         NOT NULL,
    important          BOOLEAN      NOT NULL DEFAULT FALSE,
    target_count       TINYINT      NOT NULL DEFAULT 1,
    estimated_minutes  SMALLINT     NULL,
    created_at         DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    KEY ix_todo_member_week (member_id, week_start_date),
    CONSTRAINT fk_todo_member FOREIGN KEY (member_id) REFERENCES member (id) ON DELETE CASCADE,
    CONSTRAINT fk_todo_category FOREIGN KEY (category_id) REFERENCES category (id) ON DELETE SET NULL,
    CONSTRAINT ck_todo_target_count CHECK (target_count >= 1)
);

CREATE TABLE fixed_schedule (
    id                 BIGINT       NOT NULL AUTO_INCREMENT,
    member_id          BIGINT       NOT NULL,
    title              VARCHAR(100) NOT NULL,
    day_of_week        TINYINT      NULL COMMENT '매주 반복할 요일. 1=월요일',
    schedule_date      DATE         NULL COMMENT '한 번만 있는 일정의 날짜',
    start_minute       SMALLINT     NOT NULL,
    end_minute         SMALLINT     NOT NULL,
    external_event_id  VARCHAR(255) NULL COMMENT 'Google 캘린더에서 가져온 일정의 식별자',
    PRIMARY KEY (id),
    KEY ix_fixed_schedule_member (member_id),
    CONSTRAINT uk_fixed_schedule_external UNIQUE (member_id, external_event_id),
    CONSTRAINT fk_fixed_schedule_member FOREIGN KEY (member_id) REFERENCES member (id) ON DELETE CASCADE,
    CONSTRAINT ck_fixed_schedule_when CHECK ((day_of_week IS NULL) <> (schedule_date IS NULL)),
    CONSTRAINT ck_fixed_schedule_range CHECK (start_minute >= 0 AND start_minute < end_minute AND end_minute <= 1440)
);

CREATE TABLE plan_block (
    id                 BIGINT       NOT NULL AUTO_INCREMENT,
    member_id          BIGINT       NOT NULL,
    todo_id            BIGINT       NULL,
    fixed_schedule_id  BIGINT       NULL,
    title              VARCHAR(100) NOT NULL,
    planner_date       DATE         NOT NULL,
    start_minute       SMALLINT     NOT NULL,
    end_minute         SMALLINT     NOT NULL,
    status             VARCHAR(10)  NOT NULL DEFAULT 'NONE' COMMENT 'NONE, DONE, PARTIAL, MISSED',
    PRIMARY KEY (id),
    KEY ix_plan_block_member_date (member_id, planner_date),
    CONSTRAINT fk_plan_block_member FOREIGN KEY (member_id) REFERENCES member (id) ON DELETE CASCADE,
    CONSTRAINT fk_plan_block_todo FOREIGN KEY (todo_id) REFERENCES todo (id) ON DELETE CASCADE,
    CONSTRAINT fk_plan_block_fixed FOREIGN KEY (fixed_schedule_id) REFERENCES fixed_schedule (id) ON DELETE SET NULL,
    CONSTRAINT ck_plan_block_range CHECK (start_minute >= 0 AND start_minute < end_minute AND end_minute <= 1440)
);

CREATE TABLE do_record (
    id             BIGINT       NOT NULL AUTO_INCREMENT,
    member_id      BIGINT       NOT NULL,
    plan_block_id  BIGINT       NULL COMMENT '없으면 계획에 없던 활동',
    category_id    BIGINT       NULL,
    title          VARCHAR(100) NOT NULL,
    planner_date   DATE         NOT NULL,
    start_minute   SMALLINT     NOT NULL,
    end_minute     SMALLINT     NOT NULL,
    PRIMARY KEY (id),
    KEY ix_do_record_member_date (member_id, planner_date),
    CONSTRAINT fk_do_record_member FOREIGN KEY (member_id) REFERENCES member (id) ON DELETE CASCADE,
    CONSTRAINT fk_do_record_plan FOREIGN KEY (plan_block_id) REFERENCES plan_block (id) ON DELETE SET NULL,
    CONSTRAINT fk_do_record_category FOREIGN KEY (category_id) REFERENCES category (id) ON DELETE SET NULL,
    CONSTRAINT ck_do_record_range CHECK (start_minute >= 0 AND start_minute < end_minute AND end_minute <= 1440)
);

CREATE TABLE reflection (
    id          BIGINT      NOT NULL AUTO_INCREMENT,
    member_id   BIGINT      NOT NULL,
    period      VARCHAR(10) NOT NULL COMMENT 'DAY, WEEK',
    start_date  DATE        NOT NULL,
    content     TEXT        NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_reflection_member_period UNIQUE (member_id, period, start_date),
    CONSTRAINT fk_reflection_member FOREIGN KEY (member_id) REFERENCES member (id) ON DELETE CASCADE
);

CREATE TABLE notification_setting (
    member_id  BIGINT      NOT NULL,
    type       VARCHAR(20) NOT NULL COMMENT 'PLAN_START, DAILY_RECORD, WEEKLY_PLAN',
    enabled    BOOLEAN     NOT NULL DEFAULT TRUE,
    PRIMARY KEY (member_id, type),
    CONSTRAINT fk_notification_setting_member FOREIGN KEY (member_id) REFERENCES member (id) ON DELETE CASCADE
);
