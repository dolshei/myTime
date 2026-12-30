package com.mytime.auth;

import com.mytime.auth.AuthController.CodeSent;
import com.mytime.auth.AuthController.ConfirmRequest;
import com.mytime.auth.SocialTokenVerifier.SocialProfile;
import com.mytime.member.Provider;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.server.resource.authentication.BearerTokenAuthentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 로그인 방법을 연결하고 해제한다. 최근에 본인을 확인하지 않았으면 VERIFY_REQUIRED로 답한다. */
@RestController
@RequestMapping("/api/me/identities")
class IdentityController {

    record PasswordRequest(@NotBlank(message = "비밀번호를 입력해 주세요.") String password) {
    }

    record TokenRequest(@NotBlank(message = "로그인 정보가 없어요.") String idToken) {
    }

    record EmailRequest(
            @NotBlank(message = AuthController.EMAIL) @Email(message = AuthController.EMAIL)
            @Size(max = 255, message = AuthController.EMAIL) String email,
            @NotNull(message = AuthController.PASSWORD) @Size(min = 8, message = AuthController.PASSWORD) String password) {
    }

    private final AuthService auth;
    private final SocialTokenVerifier socialTokens;

    IdentityController(AuthService auth, SocialTokenVerifier socialTokens) {
        this.auth = auth;
        this.socialTokens = socialTokens;
    }

    @PostMapping("/email/verify")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void verifyPassword(@CurrentMember Long memberId, BearerTokenAuthentication session,
            @Valid @RequestBody PasswordRequest request) {
        auth.verifyPassword(memberId, tokenOf(session), request.password());
    }

    @PostMapping("/google/verify")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void verifyGoogle(@CurrentMember Long memberId, BearerTokenAuthentication session, @Valid @RequestBody TokenRequest request) {
        verifySocial(memberId, session, Provider.GOOGLE, request);
    }

    @PostMapping("/apple/verify")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void verifyApple(@CurrentMember Long memberId, BearerTokenAuthentication session, @Valid @RequestBody TokenRequest request) {
        verifySocial(memberId, session, Provider.APPLE, request);
    }

    @PostMapping("/google")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void linkGoogle(@CurrentMember Long memberId, BearerTokenAuthentication session, @Valid @RequestBody TokenRequest request) {
        linkSocial(memberId, session, Provider.GOOGLE, request);
    }

    @PostMapping("/apple")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void linkApple(@CurrentMember Long memberId, BearerTokenAuthentication session, @Valid @RequestBody TokenRequest request) {
        linkSocial(memberId, session, Provider.APPLE, request);
    }

    @PostMapping("/email")
    CodeSent requestEmail(@CurrentMember Long memberId, BearerTokenAuthentication session,
            @Valid @RequestBody EmailRequest request) {
        return new CodeSent(auth.requestEmailLink(memberId, tokenOf(session), request.email(), request.password()));
    }

    @PostMapping("/email/confirm")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void confirmEmail(@CurrentMember Long memberId, @Valid @RequestBody ConfirmRequest request) {
        auth.confirmEmailLink(memberId, request.requestId(), request.code());
    }

    @DeleteMapping("/{provider:google|apple|email}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void unlink(@CurrentMember Long memberId, BearerTokenAuthentication session, @PathVariable String provider) {
        auth.unlink(memberId, tokenOf(session), switch (provider) {
            case "google" -> Provider.GOOGLE;
            case "apple" -> Provider.APPLE;
            default -> Provider.EMAIL;
        });
    }

    private void verifySocial(Long memberId, BearerTokenAuthentication session, Provider provider, TokenRequest request) {
        SocialProfile profile = socialTokens.verify(provider, request.idToken());
        auth.verifySocial(memberId, tokenOf(session), provider, profile);
    }

    private void linkSocial(Long memberId, BearerTokenAuthentication session, Provider provider, TokenRequest request) {
        SocialProfile profile = socialTokens.verify(provider, request.idToken());
        auth.linkSocial(memberId, tokenOf(session), provider, profile);
    }

    private static String tokenOf(BearerTokenAuthentication session) {
        return session.getToken().getTokenValue();
    }
}
