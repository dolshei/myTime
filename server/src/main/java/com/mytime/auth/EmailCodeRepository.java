package com.mytime.auth;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface EmailCodeRepository extends JpaRepository<EmailCode, String> {

    long countByEmailAndCreatedAtAfter(String email, Instant since);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from EmailCode c where c.id = :id")
    Optional<EmailCode> findForUpdate(String id);

    @Modifying
    @Query("delete from EmailCode c where c.id = :id")
    void deleteCode(String id);

    @Modifying
    @Query("delete from EmailCode c where c.createdAt < :before")
    void deleteOlderThan(Instant before);
}
