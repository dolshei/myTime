package com.mytime.auth;

import com.mytime.common.ApiException;
import com.mytime.member.Provider;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Component;

/** 앱이 Google이나 Apple에서 받은 ID 토큰의 서명, 발급자, 대상 앱, 만료를 확인한다. */
@Component
public class SocialTokenVerifier {

    /** email은 제공자가 소유를 확인한 경우에만 채운다. */
    public record SocialProfile(String subject, String email) {
    }

    private final Map<Provider, JwtDecoder> decoders = new EnumMap<>(Provider.class);

    SocialTokenVerifier(AuthProperties properties) {
        register(Provider.GOOGLE, "https://www.googleapis.com/oauth2/v3/certs",
                Set.of("https://accounts.google.com", "accounts.google.com"), properties.googleClientIds());
        register(Provider.APPLE, "https://appleid.apple.com/auth/keys",
                Set.of("https://appleid.apple.com"), properties.appleClientIds());
    }

    private void register(Provider provider, String keys, Set<String> issuers, List<String> clientIds) {
        if (clientIds == null || clientIds.isEmpty()) {
            return;
        }
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(keys).build();
        decoder.setJwtValidator(validator(issuers, clientIds));
        decoders.put(provider, decoder);
    }

    static OAuth2TokenValidator<Jwt> validator(Set<String> issuers, List<String> clientIds) {
        return new DelegatingOAuth2TokenValidator<>(
                new JwtTimestampValidator(),
                new JwtClaimValidator<Object>("iss", iss -> iss != null && issuers.contains(iss.toString())),
                new JwtClaimValidator<List<String>>("aud", aud -> aud != null && aud.stream().anyMatch(clientIds::contains)),
                new JwtClaimValidator<Object>("exp", exp -> exp != null));
    }

    public SocialProfile verify(Provider provider, String idToken) {
        JwtDecoder decoder = decoders.get(provider);
        if (decoder == null) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "PROVIDER_UNAVAILABLE", "아직 준비 중인 로그인 방식이에요.");
        }
        try {
            return profile(decoder.decode(idToken));
        } catch (BadJwtException e) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_SOCIAL_TOKEN", "로그인을 확인하지 못했어요. 다시 시도해 주세요.");
        }
    }

    /** Apple은 email_verified를 문자열로 보내기도 한다. */
    static SocialProfile profile(Jwt jwt) {
        String email = jwt.getClaimAsString("email");
        boolean verified = "true".equals(String.valueOf(jwt.getClaims().get("email_verified")));
        return new SocialProfile(jwt.getSubject(), email != null && verified ? email.toLowerCase(Locale.ROOT) : null);
    }
}
