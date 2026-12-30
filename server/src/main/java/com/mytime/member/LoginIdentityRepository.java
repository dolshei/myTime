package com.mytime.member;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

public interface LoginIdentityRepository extends JpaRepository<LoginIdentity, Long> {

    /** 실패 횟수를 정확히 세도록 잠그고 읽는다. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<LoginIdentity> findByProviderAndSubject(Provider provider, String subject);

    Optional<LoginIdentity> findByMemberIdAndProvider(Long memberId, Provider provider);

    List<LoginIdentity> findByMemberIdOrderById(Long memberId);
}
