package com.mytime.member;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.time.Duration;
import java.time.Instant;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
public class LoginIdentity {

    private static final int MAX_FAILURES = 10;
    private static final Duration LOCK = Duration.ofMinutes(15);

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long memberId;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private Provider provider;

    private String subject;

    private String passwordHash;

    private Instant verifiedAt;

    @JdbcTypeCode(SqlTypes.TINYINT)
    private int failedCount;

    private Instant lockedUntil;

    protected LoginIdentity() {
    }

    private LoginIdentity(Long memberId, Provider provider, String subject, String passwordHash, Instant now) {
        this.memberId = memberId;
        this.provider = provider;
        this.subject = subject;
        this.passwordHash = passwordHash;
        this.verifiedAt = now;
    }

    public static LoginIdentity email(Long memberId, String email, String passwordHash, Instant now) {
        return new LoginIdentity(memberId, Provider.EMAIL, email, passwordHash, now);
    }

    public static LoginIdentity social(Long memberId, Provider provider, String subject, Instant now) {
        return new LoginIdentity(memberId, provider, subject, null, now);
    }

    public boolean isLocked(Instant now) {
        return lockedUntil != null && now.isBefore(lockedUntil);
    }

    public void loginFailed(Instant now) {
        failedCount++;
        if (failedCount >= MAX_FAILURES) {
            failedCount = 0;
            lockedUntil = now.plus(LOCK);
        }
    }

    public void loginSucceeded() {
        failedCount = 0;
        lockedUntil = null;
    }

    public void changePassword(String passwordHash) {
        this.passwordHash = passwordHash;
        loginSucceeded();
    }

    public Long getMemberId() {
        return memberId;
    }

    public Provider getProvider() {
        return provider;
    }

    public String getPasswordHash() {
        return passwordHash;
    }
}
