package com.mytime.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.mytime.auth.SocialTokenVerifier.SocialProfile;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

class SocialTokenVerifierTest {

    private static final String ISSUER = "https://accounts.google.com";
    private static RSAKey key;
    private static NimbusJwtDecoder decoder;

    @BeforeAll
    static void setUp() throws Exception {
        key = new RSAKeyGenerator(2048).generate();
        decoder = NimbusJwtDecoder.withPublicKey(key.toRSAPublicKey()).build();
        decoder.setJwtValidator(SocialTokenVerifier.validator(Set.of(ISSUER), List.of("our-app")));
    }

    @Test
    void 우리_앱에_발급된_토큰을_받아들인다() throws Exception {
        String token = sign(key, claims().claim("email", "Me@Example.com").claim("email_verified", "true"));
        assertThat(SocialTokenVerifier.profile(decoder.decode(token)))
                .isEqualTo(new SocialProfile("user-1", "me@example.com"));
    }

    @Test
    void 확인되지_않은_이메일은_쓰지_않는다() throws Exception {
        String token = sign(key, claims().claim("email", "me@example.com").claim("email_verified", false));
        assertThat(SocialTokenVerifier.profile(decoder.decode(token)).email()).isNull();
    }

    @Test
    void 잘못된_토큰을_거부한다() throws Exception {
        assertRejected(sign(key, claims().audience("other-app")));
        assertRejected(sign(key, claims().issuer("https://evil.example.com")));
        assertRejected(sign(key, claims().expirationTime(Date.from(Instant.now().minusSeconds(600)))));
        assertRejected(sign(key, claims().expirationTime(null)));
        assertRejected(sign(new RSAKeyGenerator(2048).generate(), claims()));
        assertRejected("not-a-token");
    }

    private static void assertRejected(String token) {
        assertThatThrownBy(() -> decoder.decode(token)).isInstanceOf(BadJwtException.class);
    }

    private static JWTClaimsSet.Builder claims() {
        return new JWTClaimsSet.Builder().issuer(ISSUER).audience("our-app").subject("user-1")
                .expirationTime(Date.from(Instant.now().plusSeconds(600)));
    }

    private static String sign(RSAKey key, JWTClaimsSet.Builder claims) throws JOSEException {
        SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.RS256), claims.build());
        jwt.sign(new RSASSASigner(key));
        return jwt.serialize();
    }
}
