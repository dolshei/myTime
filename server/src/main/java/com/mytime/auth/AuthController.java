package com.mytime.auth;

import com.mytime.auth.SocialTokenVerifier.SocialProfile;
import com.mytime.member.Provider;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.server.resource.authentication.BearerTokenAuthentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
class AuthController {

    private static final String EMAIL = "이메일 주소를 확인해 주세요.";
    private static final String PASSWORD = "비밀번호는 8자 이상이어야 해요.";
    private static final String CODE = "6자리 번호를 입력해 주세요.";

    record SignupRequest(
            @NotBlank(message = EMAIL) @Email(message = EMAIL) @Size(max = 255, message = EMAIL) String email,
            @NotNull(message = PASSWORD) @Size(min = 8, message = PASSWORD) String password,
            @AssertTrue(message = "필수 약관에 동의해 주세요.") boolean agreedToTerms) {
    }

    record ConfirmRequest(
            @NotBlank(message = CODE) String requestId,
            @NotNull(message = CODE) @Pattern(regexp = "[0-9]{6}", message = CODE) String code) {
    }

    record LoginRequest(@NotBlank(message = EMAIL) String email, @NotNull(message = PASSWORD) String password) {
    }

    record ResetRequest(@NotBlank(message = EMAIL) @Email(message = EMAIL) @Size(max = 255, message = EMAIL) String email) {
    }

    record ResetConfirmRequest(
            @NotBlank(message = CODE) String requestId,
            @NotNull(message = CODE) @Pattern(regexp = "[0-9]{6}", message = CODE) String code,
            @NotNull(message = PASSWORD) @Size(min = 8, message = PASSWORD) String newPassword) {
    }

    record SocialRequest(@NotBlank(message = "로그인 정보가 없어요.") String idToken, String name, boolean agreedToTerms) {
    }

    record CodeSent(String requestId) {
    }

    record Token(String token) {
    }

    private final AuthService auth;
    private final SessionService sessions;
    private final SocialTokenVerifier socialTokens;

    AuthController(AuthService auth, SessionService sessions, SocialTokenVerifier socialTokens) {
        this.auth = auth;
        this.sessions = sessions;
        this.socialTokens = socialTokens;
    }

    @PostMapping("/signup")
    CodeSent signup(@Valid @RequestBody SignupRequest request) {
        return new CodeSent(auth.requestSignup(request.email(), request.password()));
    }

    @PostMapping("/signup/confirm")
    Token confirmSignup(@Valid @RequestBody ConfirmRequest request) {
        return new Token(auth.confirmSignup(request.requestId(), request.code()));
    }

    @PostMapping("/login")
    Token login(@Valid @RequestBody LoginRequest request) {
        return new Token(auth.login(request.email(), request.password()));
    }

    @PostMapping("/password-reset")
    CodeSent requestReset(@Valid @RequestBody ResetRequest request) {
        return new CodeSent(auth.requestPasswordReset(request.email()));
    }

    @PostMapping("/password-reset/confirm")
    Token confirmReset(@Valid @RequestBody ResetConfirmRequest request) {
        return new Token(auth.resetPassword(request.requestId(), request.code(), request.newPassword()));
    }

    @PostMapping("/google")
    Token google(@Valid @RequestBody SocialRequest request) {
        return social(Provider.GOOGLE, request);
    }

    @PostMapping("/apple")
    Token apple(@Valid @RequestBody SocialRequest request) {
        return social(Provider.APPLE, request);
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void logout(BearerTokenAuthentication authentication) {
        sessions.revoke(authentication.getToken().getTokenValue());
    }

    /** 외부 서버에서 공개 키를 받는 동안 데이터베이스 연결을 잡지 않도록 토큰을 먼저 확인한다. */
    private Token social(Provider provider, SocialRequest request) {
        SocialProfile profile = socialTokens.verify(provider, request.idToken());
        return new Token(auth.socialLogin(provider, profile, request.name(), request.agreedToTerms()));
    }
}
