package com.mytime.auth;

import com.mytime.auth.AuthMailer.Mail;
import com.mytime.auth.EmailCode.Purpose;
import com.mytime.auth.SocialTokenVerifier.SocialProfile;
import com.mytime.common.ApiException;
import com.mytime.member.LoginIdentity;
import com.mytime.member.LoginIdentityRepository;
import com.mytime.member.Member;
import com.mytime.member.MemberRepository;
import com.mytime.member.MemberService;
import com.mytime.member.Provider;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 오류로 끝나도 시도 횟수는 저장해야 하므로 ApiException에는 되돌리지 않는다. */
@Service
@Transactional(noRollbackFor = ApiException.class)
class AuthService {

    private static final int MAX_MAILS_PER_HOUR = 5;
    private static final int MAX_PASSWORD_BYTES = 72;

    private final MemberService memberService;
    private final MemberRepository members;
    private final LoginIdentityRepository identities;
    private final EmailCodeRepository codes;
    private final SessionService sessions;
    private final SocialTokenVerifier socialTokens;
    private final PasswordEncoder passwords;
    private final ApplicationEventPublisher events;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();
    private final String dummyHash;

    AuthService(MemberService memberService, MemberRepository members, LoginIdentityRepository identities,
            EmailCodeRepository codes, SessionService sessions, SocialTokenVerifier socialTokens,
            PasswordEncoder passwords, ApplicationEventPublisher events, Clock clock) {
        this.memberService = memberService;
        this.members = members;
        this.identities = identities;
        this.codes = codes;
        this.sessions = sessions;
        this.socialTokens = socialTokens;
        this.passwords = passwords;
        this.events = events;
        this.clock = clock;
        this.dummyHash = passwords.encode(UUID.randomUUID().toString());
    }

    /**
     * 확인 번호를 보내고 요청 id를 돌려준다. 이미 가입한 이메일이어도 응답은 같고, 메일로만 알린다.
     * 비밀번호는 요청 id에 묶이므로, 다른 사람이 같은 이메일로 가입을 시도해도 섞이지 않는다.
     */
    String requestSignup(String rawEmail, String password) {
        String email = normalize(rawEmail);
        String passwordHash = encode(password);
        String code = newCode();
        String id = saveCode(Purpose.SIGNUP, email, code, passwordHash, null);
        Optional<Long> existing = ownerOf(email);
        if (existing.isPresent()) {
            sendMail(email, "[MyTime] 이미 가입한 이메일이에요",
                    "이 이메일은 %s(으)로 이미 가입되어 있어요. 앱에서 같은 방법으로 로그인해 주세요.\n\n직접 요청하지 않았다면 이 메일을 무시해 주세요."
                            .formatted(providerNames(existing.get())));
        } else {
            sendCode(email, "가입 확인 번호", code);
        }
        return id;
    }

    String confirmSignup(String id, String code) {
        EmailCode confirmed = confirm(id, Purpose.SIGNUP, code);
        if (ownerOf(confirmed.getEmail()).isPresent()) {
            throw invalidCode();
        }
        Instant now = clock.instant();
        Member member = memberService.join(confirmed.getEmail(), null, now);
        identities.save(LoginIdentity.email(member.getId(), confirmed.getEmail(), confirmed.getPasswordHash(), now));
        return sessions.issue(member.getId());
    }

    String login(String rawEmail, String password) {
        Instant now = clock.instant();
        LoginIdentity identity = identities.findByProviderAndSubject(Provider.EMAIL, normalize(rawEmail)).orElse(null);
        // 가입하지 않은 이메일도 같은 시간이 걸리게 한다.
        boolean matches = passwords.matches(password, identity == null ? dummyHash : identity.getPasswordHash());
        if (identity == null || identity.isLocked(now)) {
            throw invalidCredentials();
        }
        if (!matches) {
            identity.loginFailed(now);
            throw invalidCredentials();
        }
        identity.loginSucceeded();
        return sessions.issue(identity.getMemberId());
    }

    String requestPasswordReset(String rawEmail) {
        String email = normalize(rawEmail);
        String code = newCode();
        String id = saveCode(Purpose.RESET, email, code, null, null);
        if (identities.findByProviderAndSubject(Provider.EMAIL, email).isPresent()) {
            sendCode(email, "비밀번호 재설정 번호", code);
        } else {
            members.findByEmail(email).ifPresent(member -> sendMail(email, "[MyTime] 비밀번호가 없는 계정이에요",
                    "이 이메일은 %s(으)로 가입되어 있어 비밀번호가 없어요. 앱에서 같은 방법으로 로그인해 주세요."
                            .formatted(providerNames(member.getId()))));
        }
        return id;
    }

    /** 비밀번호를 바꾸면 다른 기기의 로그인은 모두 끊는다. */
    String resetPassword(String id, String code, String newPassword) {
        String passwordHash = encode(newPassword);
        EmailCode confirmed = confirm(id, Purpose.RESET, code);
        LoginIdentity identity = identities.findByProviderAndSubject(Provider.EMAIL, confirmed.getEmail())
                .orElseThrow(AuthService::invalidCode);
        identity.changePassword(passwordHash);
        sessions.revokeAll(identity.getMemberId());
        return sessions.issue(identity.getMemberId());
    }

    String socialLogin(Provider provider, SocialProfile profile, String name, boolean agreedToTerms) {
        Optional<LoginIdentity> identity = identities.findByProviderAndSubject(provider, profile.subject());
        if (identity.isPresent()) {
            return sessions.issue(identity.get().getMemberId());
        }
        if (profile.email() != null) {
            ownerOf(profile.email()).ifPresent(memberId -> {
                throw new ApiException(HttpStatus.CONFLICT, "ACCOUNT_EXISTS",
                        "이미 %s(으)로 가입한 이메일이에요. 같은 방법으로 로그인해 주세요.".formatted(providerNames(memberId)),
                        Map.of("providers", memberService.providers(memberId)));
            });
        }
        if (!agreedToTerms) {
            throw new ApiException(HttpStatus.CONFLICT, "TERMS_REQUIRED", "약관에 동의하면 가입할 수 있어요.");
        }
        Instant now = clock.instant();
        Member member = memberService.join(profile.email(), name, now);
        identities.save(LoginIdentity.social(member.getId(), provider, profile.subject(), now));
        return sessions.issue(member.getId());
    }

    /** 틀려도 로그인이 끊기지 않도록 401이 아닌 오류로 답한다. */
    void verifyPassword(Long memberId, String token, String password) {
        Instant now = clock.instant();
        LoginIdentity identity = identities.findByMemberIdAndProvider(memberId, Provider.EMAIL)
                .orElseThrow(AuthService::notVerified);
        if (identity.isLocked(now)) {
            throw notVerified();
        }
        if (!passwords.matches(password, identity.getPasswordHash())) {
            identity.loginFailed(now);
            throw notVerified();
        }
        identity.loginSucceeded();
        sessions.markVerified(token);
    }

    void verifySocial(Long memberId, String token, Provider provider, SocialProfile profile) {
        identities.findByProviderAndSubject(provider, profile.subject())
                .filter(identity -> identity.getMemberId().equals(memberId))
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "NOT_VERIFIED",
                        "이 MyTime 계정에 연결된 계정이 아니에요. 다른 계정으로 확인해 주세요."));
        sessions.markVerified(token);
    }

    void linkSocial(Long memberId, String token, Provider provider, SocialProfile profile) {
        Member member = startChange(memberId, token);
        checkNotLinked(memberId, provider);
        if (identities.findByProviderAndSubject(provider, profile.subject()).isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT, "IDENTITY_IN_USE",
                    "다른 MyTime 계정에서 쓰고 있는 %s 계정이에요.".formatted(nameOf(provider)));
        }
        identities.save(LoginIdentity.social(member.getId(), provider, profile.subject(), clock.instant()));
    }

    /** 다른 회원이 쓰는 이메일이어도 응답은 같고, 메일로만 알린다. */
    String requestEmailLink(Long memberId, String token, String rawEmail, String password) {
        startChange(memberId, token);
        checkNotLinked(memberId, Provider.EMAIL);
        String email = normalize(rawEmail);
        String code = newCode();
        String id = saveCode(Purpose.LINK, email, code, encode(password), memberId);
        if (ownerOf(email).filter(owner -> !owner.equals(memberId)).isPresent()) {
            sendMail(email, "[MyTime] 이미 다른 계정에서 쓰는 이메일이에요",
                    "이 이메일은 다른 MyTime 계정에서 쓰고 있어 연결할 수 없어요.\n\n직접 요청하지 않았다면 이 메일을 무시해 주세요.");
        } else {
            sendCode(email, "이메일 연결 번호", code);
        }
        return id;
    }

    /** 메일을 기다리는 동안 시간이 지날 수 있으므로 본인 확인은 번호를 요청할 때만 한다. */
    void confirmEmailLink(Long memberId, String id, String code) {
        Member member = members.findForUpdate(memberId).orElseThrow();
        EmailCode confirmed = confirm(id, Purpose.LINK, code);
        if (!memberId.equals(confirmed.getMemberId())
                || ownerOf(confirmed.getEmail()).filter(owner -> !owner.equals(memberId)).isPresent()) {
            throw invalidCode();
        }
        checkNotLinked(memberId, Provider.EMAIL);
        identities.save(LoginIdentity.email(memberId, confirmed.getEmail(), confirmed.getPasswordHash(), clock.instant()));
        member.fillEmail(confirmed.getEmail());
    }

    void unlink(Long memberId, String token, Provider provider) {
        startChange(memberId, token);
        LoginIdentity identity = identities.findByMemberIdAndProvider(memberId, provider)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "NOT_LINKED", "연결되어 있지 않은 로그인 방법이에요."));
        if (memberService.providers(memberId).size() == 1) {
            throw new ApiException(HttpStatus.CONFLICT, "LAST_IDENTITY", "마지막 로그인 방법은 해제할 수 없어요. 다른 방법을 먼저 연결해 주세요.");
        }
        identities.delete(identity);
    }

    /** 최근에 본인을 확인했는지 보고, 한 회원의 변경을 차례로 처리하도록 잠근다. */
    private Member startChange(Long memberId, String token) {
        if (!sessions.isVerified(token)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "VERIFY_REQUIRED", "먼저 본인을 확인해 주세요.");
        }
        return members.findForUpdate(memberId).orElseThrow();
    }

    private void checkNotLinked(Long memberId, Provider provider) {
        if (identities.findByMemberIdAndProvider(memberId, provider).isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT, "ALREADY_LINKED", "이미 연결한 로그인 방법이에요.");
        }
    }

    /** 연결한 로그인 이메일은 회원 정보의 이메일과 다를 수 있으므로 둘 다 찾는다. */
    private Optional<Long> ownerOf(String email) {
        return members.findByEmail(email).map(Member::getId)
                .or(() -> identities.findByProviderAndSubject(Provider.EMAIL, email).map(LoginIdentity::getMemberId));
    }

    void deleteOldCodes() {
        codes.deleteOlderThan(clock.instant().minus(Duration.ofDays(1)));
    }

    private String saveCode(Purpose purpose, String email, String code, String passwordHash, Long memberId) {
        Instant now = clock.instant();
        if (codes.countByEmailAndCreatedAtAfter(email, now.minus(Duration.ofHours(1))) >= MAX_MAILS_PER_HOUR) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "TOO_MANY_MAILS", "메일을 너무 많이 요청했어요. 1시간 뒤에 다시 시도해 주세요.");
        }
        return codes.save(new EmailCode(UUID.randomUUID().toString(), purpose, email, code, passwordHash, memberId, now)).getId();
    }

    private EmailCode confirm(String id, Purpose purpose, String code) {
        EmailCode found = codes.findForUpdate(id)
                .filter(candidate -> candidate.getPurpose() == purpose)
                .orElseThrow(AuthService::invalidCode);
        if (!found.matches(code, clock.instant())) {
            throw invalidCode();
        }
        codes.deleteCode(id);
        return found;
    }

    private void sendCode(String email, String title, String code) {
        sendMail(email, "[MyTime] %s %s".formatted(title, code),
                "앱에 아래 번호를 입력해 주세요. %d분 동안 쓸 수 있어요.\n\n%s\n\n직접 요청하지 않았다면 이 메일을 무시해 주세요."
                        .formatted(EmailCode.LIFETIME.toMinutes(), code));
    }

    private void sendMail(String to, String subject, String text) {
        events.publishEvent(new Mail(to, subject, text));
    }

    private String newCode() {
        return "%06d".formatted(random.nextInt(1_000_000));
    }

    /** BCrypt는 72바이트까지만 쓰므로 더 긴 비밀번호는 받지 않는다. */
    private String encode(String password) {
        if (password.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_INPUT", "비밀번호가 너무 길어요.");
        }
        return passwords.encode(password);
    }

    private String providerNames(Long memberId) {
        return memberService.providers(memberId).stream().map(AuthService::nameOf).collect(Collectors.joining(", "));
    }

    private static String nameOf(Provider provider) {
        return switch (provider) {
            case GOOGLE -> "Google";
            case APPLE -> "Apple";
            case EMAIL -> "이메일";
        };
    }

    private static String normalize(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }

    private static ApiException invalidCode() {
        return new ApiException(HttpStatus.BAD_REQUEST, "INVALID_CODE", "번호가 맞지 않거나 시간이 지났어요. 번호를 다시 확인하거나 새로 받아 주세요.");
    }

    private static ApiException notVerified() {
        return new ApiException(HttpStatus.BAD_REQUEST, "NOT_VERIFIED",
                "비밀번호가 맞지 않아요. 여러 번 틀리면 15분 동안 확인할 수 없어요.");
    }

    private static ApiException invalidCredentials() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS",
                "이메일 또는 비밀번호가 맞지 않아요. 여러 번 틀리면 15분 동안 로그인할 수 없어요.");
    }
}
