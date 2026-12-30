package com.mytime.auth;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.time.Instant;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
class MemberSession {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long memberId;

    @JdbcTypeCode(SqlTypes.CHAR)
    private String tokenHash;

    private Instant expiresAt;

    private Instant createdAt;

    private Instant verifiedAt;

    protected MemberSession() {
    }

    MemberSession(Long memberId, String tokenHash, Instant createdAt, Instant expiresAt) {
        this.memberId = memberId;
        this.tokenHash = tokenHash;
        this.createdAt = createdAt;
        this.verifiedAt = createdAt;
        this.expiresAt = expiresAt;
    }

    void extendTo(Instant expiresAt) {
        this.expiresAt = expiresAt;
    }

    void verified(Instant now) {
        this.verifiedAt = now;
    }

    Instant getVerifiedAt() {
        return verifiedAt;
    }

    Long getMemberId() {
        return memberId;
    }

    Instant getExpiresAt() {
        return expiresAt;
    }
}
