ALTER TABLE member
    ADD COLUMN terms_agreed_at DATETIME(6) NULL,
    ADD CONSTRAINT uk_member_email UNIQUE (email);

ALTER TABLE login_identity
    ADD COLUMN failed_count TINYINT NOT NULL DEFAULT 0,
    ADD COLUMN locked_until DATETIME(6) NULL;

CREATE TABLE member_session (
    id          BIGINT      NOT NULL AUTO_INCREMENT,
    member_id   BIGINT      NOT NULL,
    token_hash  CHAR(64)    NOT NULL COMMENT '토큰 원문은 저장하지 않는다',
    expires_at  DATETIME(6) NOT NULL,
    created_at  DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_member_session_token UNIQUE (token_hash),
    KEY ix_member_session_expires (expires_at),
    CONSTRAINT fk_member_session_member FOREIGN KEY (member_id) REFERENCES member (id) ON DELETE CASCADE
);

-- 가입 정보는 이메일을 인증할 때까지 여기에만 둔다. 인증 전에는 회원을 만들지 않는다.
CREATE TABLE email_code (
    id             CHAR(36)     NOT NULL,
    purpose        VARCHAR(10)  NOT NULL COMMENT 'SIGNUP, RESET',
    email          VARCHAR(255) NOT NULL,
    code_hash      CHAR(64)     NOT NULL,
    password_hash  VARCHAR(255) NULL,
    attempts       TINYINT      NOT NULL DEFAULT 0,
    expires_at     DATETIME(6)  NOT NULL,
    created_at     DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    KEY ix_email_code_email (email, created_at),
    KEY ix_email_code_created (created_at)
);
