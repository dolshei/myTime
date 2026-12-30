ALTER TABLE member
    ADD COLUMN onboarded_at DATETIME(6) NULL COMMENT '초기 설정을 마쳤거나 건너뛴 시각';
