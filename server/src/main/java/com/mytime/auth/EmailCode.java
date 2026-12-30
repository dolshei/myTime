package com.mytime.auth;

import com.mytime.common.Hashes;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import java.time.Duration;
import java.time.Instant;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.springframework.data.domain.Persistable;

/** 메일로 보낸 6자리 확인 번호. */
@Entity
class EmailCode implements Persistable<String> {

    enum Purpose {
        SIGNUP, RESET, LINK
    }

    static final Duration LIFETIME = Duration.ofMinutes(10);
    private static final int MAX_ATTEMPTS = 5;

    @Id
    @JdbcTypeCode(SqlTypes.CHAR)
    private String id;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private Purpose purpose;

    private String email;

    @JdbcTypeCode(SqlTypes.CHAR)
    private String codeHash;

    private String passwordHash;

    /** 로그인 방법을 추가하는 회원. LINK에만 있다. */
    private Long memberId;

    @JdbcTypeCode(SqlTypes.TINYINT)
    private int attempts;

    private Instant expiresAt;

    private Instant createdAt;

    protected EmailCode() {
    }

    EmailCode(String id, Purpose purpose, String email, String code, String passwordHash, Long memberId,
            Instant now) {
        this.id = id;
        this.purpose = purpose;
        this.email = email;
        this.codeHash = Hashes.sha256(id + code);
        this.passwordHash = passwordHash;
        this.memberId = memberId;
        this.createdAt = now;
        this.expiresAt = now.plus(LIFETIME);
    }

    /** 맞는지 확인하면서 시도 횟수를 센다. */
    boolean matches(String code, Instant now) {
        if (attempts >= MAX_ATTEMPTS || !now.isBefore(expiresAt)) {
            return false;
        }
        attempts++;
        return codeHash.equals(Hashes.sha256(id + code));
    }

    Purpose getPurpose() {
        return purpose;
    }

    Long getMemberId() {
        return memberId;
    }

    String getEmail() {
        return email;
    }

    String getPasswordHash() {
        return passwordHash;
    }

    @Override
    public String getId() {
        return id;
    }

    /** id를 직접 정하고 한 번만 저장하므로 save는 항상 INSERT다. */
    @Override
    public boolean isNew() {
        return true;
    }
}
