ALTER TABLE member_session
    ADD COLUMN verified_at DATETIME(6) NULL COMMENT '이 기기에서 마지막으로 본인을 확인한 시각';

UPDATE member_session SET verified_at = created_at;

ALTER TABLE member_session
    MODIFY COLUMN verified_at DATETIME(6) NOT NULL COMMENT '이 기기에서 마지막으로 본인을 확인한 시각';

ALTER TABLE email_code
    MODIFY COLUMN purpose VARCHAR(10) NOT NULL COMMENT 'SIGNUP, RESET, LINK',
    ADD COLUMN member_id BIGINT NULL COMMENT 'LINK에만 사용',
    ADD CONSTRAINT fk_email_code_member FOREIGN KEY (member_id) REFERENCES member (id) ON DELETE CASCADE;
