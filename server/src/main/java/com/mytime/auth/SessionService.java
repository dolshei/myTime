package com.mytime.auth;

import com.mytime.common.Hashes;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import org.springframework.security.oauth2.core.DefaultOAuth2AuthenticatedPrincipal;
import org.springframework.security.oauth2.core.OAuth2AuthenticatedPrincipal;
import org.springframework.security.oauth2.server.resource.introspection.BadOpaqueTokenException;
import org.springframework.security.oauth2.server.resource.introspection.OpaqueTokenIntrospector;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 로그인 토큰을 발급하고 확인한다. 데이터베이스에는 토큰의 해시만 두므로 언제든 끊을 수 있다. */
@Service
public class SessionService implements OpaqueTokenIntrospector {

    static final Duration LIFETIME = Duration.ofDays(60);

    /** 로그인하거나 본인을 확인한 뒤 이 시간 동안 로그인 방법을 바꿀 수 있다. */
    private static final Duration VERIFIED_FOR = Duration.ofMinutes(10);

    private final MemberSessionRepository sessions;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    SessionService(MemberSessionRepository sessions, Clock clock) {
        this.sessions = sessions;
        this.clock = clock;
    }

    @Transactional
    public String issue(Long memberId) {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        Instant now = clock.instant();
        sessions.save(new MemberSession(memberId, Hashes.sha256(token), now, now.plus(LIFETIME)));
        return token;
    }

    /** 앱을 계속 쓰면 로그인이 유지되도록 하루에 한 번 만료 시각을 늦춘다. */
    @Override
    @Transactional
    public OAuth2AuthenticatedPrincipal introspect(String token) {
        Instant now = clock.instant();
        MemberSession session = sessions.findByTokenHash(Hashes.sha256(token))
                .filter(found -> now.isBefore(found.getExpiresAt()))
                .orElseThrow(() -> new BadOpaqueTokenException("Unknown or expired token"));
        if (session.getExpiresAt().isBefore(now.plus(LIFETIME).minus(Duration.ofDays(1)))) {
            session.extendTo(now.plus(LIFETIME));
        }
        Long memberId = session.getMemberId();
        return new DefaultOAuth2AuthenticatedPrincipal(
                memberId.toString(), Map.of("memberId", memberId), List.of());
    }

    @Transactional
    public void markVerified(String token) {
        sessions.findByTokenHash(Hashes.sha256(token)).ifPresent(session -> session.verified(clock.instant()));
    }

    @Transactional(readOnly = true)
    public boolean isVerified(String token) {
        return sessions.findByTokenHash(Hashes.sha256(token))
                .filter(session -> clock.instant().isBefore(session.getVerifiedAt().plus(VERIFIED_FOR)))
                .isPresent();
    }

    @Transactional
    public void revoke(String token) {
        sessions.deleteToken(Hashes.sha256(token));
    }

    @Transactional
    public void revokeAll(Long memberId) {
        sessions.deleteAllOf(memberId);
    }

    @Transactional
    public void deleteExpired() {
        sessions.deleteExpired(clock.instant());
    }
}
