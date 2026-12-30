-- 반복 일정을 고치거나 지워도 지난주의 시간표는 그대로 남도록 적용 기간을 둔다.
ALTER TABLE fixed_schedule
    ADD COLUMN valid_from  DATE NULL COMMENT '반복 일정의 첫 날. 비어 있으면 처음부터',
    ADD COLUMN valid_until DATE NULL COMMENT '반복 일정의 마지막 날. 비어 있으면 계속';

-- 고정 일정은 plan_block에 복사하지 않으므로 쓰지 않는 열을 지우고, 완료 표시만 날짜별로 둔다.
ALTER TABLE plan_block
    DROP FOREIGN KEY fk_plan_block_fixed,
    DROP COLUMN fixed_schedule_id;

CREATE TABLE fixed_check (
    id                 BIGINT      NOT NULL AUTO_INCREMENT,
    member_id          BIGINT      NOT NULL,
    fixed_schedule_id  BIGINT      NOT NULL,
    planner_date       DATE        NOT NULL,
    status             VARCHAR(10) NOT NULL COMMENT 'DONE, PARTIAL, MISSED',
    PRIMARY KEY (id),
    CONSTRAINT uk_fixed_check_date UNIQUE (fixed_schedule_id, planner_date),
    KEY ix_fixed_check_member_date (member_id, planner_date),
    CONSTRAINT fk_fixed_check_member FOREIGN KEY (member_id) REFERENCES member (id) ON DELETE CASCADE,
    CONSTRAINT fk_fixed_check_schedule FOREIGN KEY (fixed_schedule_id) REFERENCES fixed_schedule (id) ON DELETE CASCADE
);

ALTER TABLE do_record
    ADD COLUMN kind VARCHAR(10) NOT NULL DEFAULT 'TODO' COMMENT 'TODO, FIXED, OTHER(계획에 없던 일)' AFTER plan_block_id;
