package com.mytime.auth;

import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface MemberSessionRepository extends JpaRepository<MemberSession, Long> {

    Optional<MemberSession> findByTokenHash(String tokenHash);

    @Modifying
    @Query("delete from MemberSession s where s.tokenHash = :tokenHash")
    void deleteToken(String tokenHash);

    @Modifying
    @Query("delete from MemberSession s where s.memberId = :memberId")
    void deleteAllOf(Long memberId);

    @Modifying
    @Query("delete from MemberSession s where s.expiresAt < :now")
    void deleteExpired(Instant now);
}
