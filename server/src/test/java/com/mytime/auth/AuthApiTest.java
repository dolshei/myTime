package com.mytime.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.mytime.MySqlTest;
import com.mytime.auth.SocialTokenVerifier.SocialProfile;
import com.mytime.member.Provider;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@MySqlTest
class AuthApiTest {

    private static final String EMAIL = "me@example.com";
    private static final String PASSWORD = "correct-horse";
    private static final String ID_TOKEN = "{\"idToken\":\"token\"}";
    private static final String EMAIL_BODY = "{\"email\":\"me@example.com\",\"password\":\"correct-horse\"}";

    private static int tests;

    /** 요청 횟수 제한을 다른 테스트와 나눠 쓰지 않도록 테스트마다 주소를 바꾼다. */
    private final String address = "10.0.0." + ++tests;

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    @MockitoBean
    JavaMailSender mailSender;

    @MockitoSpyBean
    SocialTokenVerifier socialTokens;

    @BeforeEach
    void clean() {
        jdbc.sql("DELETE FROM member").update();
        jdbc.sql("DELETE FROM email_code").update();
    }

    @Test
    void 이메일을_확인하면_가입되고_로그인된다() throws Exception {
        String requestId = requestSignup("Me@Example.com");
        assertThat(count("member")).isZero();
        String token = confirm(requestId, mailedCode());

        mvc.perform(get("/api/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(EMAIL))
                .andExpect(jsonPath("$.name").value("me"))
                .andExpect(jsonPath("$.providers[0]").value("EMAIL"));
        assertThat(count("category")).isEqualTo(3);
        login(PASSWORD).andExpect(status().isOk());
    }

    @Test
    void 약관_동의와_비밀번호_길이를_확인한다() throws Exception {
        send("/api/auth/signup", "{\"email\":\"me@example.com\",\"password\":\"correct-horse\",\"agreedToTerms\":false}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_INPUT"));
        send("/api/auth/signup", "{\"email\":\"me@example.com\",\"password\":\"short\",\"agreedToTerms\":true}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("비밀번호는 8자 이상이어야 해요."));
    }

    @Test
    void 확인_번호는_다섯_번까지만_시도할_수_있다() throws Exception {
        String requestId = requestSignup(EMAIL);
        String code = mailedCode();
        String wrong = code.equals("000000") ? "000001" : "000000";
        for (int i = 0; i < 5; i++) {
            confirmRequest(requestId, wrong).andExpect(status().isBadRequest());
        }
        confirmRequest(requestId, code).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_CODE"));
    }

    @Test
    void 확인_번호는_한_번만_쓸_수_있다() throws Exception {
        String requestId = requestSignup(EMAIL);
        String code = mailedCode();
        confirm(requestId, code);
        confirmRequest(requestId, code).andExpect(status().isBadRequest());
    }

    @Test
    void 이미_가입한_이메일은_메일로만_알린다() throws Exception {
        join();
        requestSignup(EMAIL);
        assertThat(lastMail().getSubject()).contains("이미 가입한");
        assertThat(lastMail().getText()).contains("이메일(으)로").doesNotContainPattern("[0-9]{6}");
    }

    @Test
    void 같은_이메일로_메일을_계속_요청할_수_없다() throws Exception {
        for (int i = 0; i < 5; i++) {
            requestSignup(EMAIL);
        }
        send("/api/auth/password-reset", "{\"email\":\"me@example.com\"}")
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void 비밀번호를_열_번_틀리면_잠긴다() throws Exception {
        join();
        for (int i = 0; i < 10; i++) {
            login("wrong-password").andExpect(status().isUnauthorized());
        }
        login(PASSWORD).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
        jdbc.sql("UPDATE login_identity SET locked_until = '2020-01-01'").update();
        login(PASSWORD).andExpect(status().isOk());
    }

    @Test
    void 비밀번호를_재설정하면_이전_로그인이_끊긴다() throws Exception {
        String oldToken = join();
        String requestId = read(send("/api/auth/password-reset", "{\"email\":\"me@example.com\"}"), "$.requestId");
        String body = "{\"requestId\":\"%s\",\"code\":\"%s\",\"newPassword\":\"new-password\"}"
                .formatted(requestId, mailedCode());
        String newToken = read(send("/api/auth/password-reset/confirm", body), "$.token");

        me(oldToken).andExpect(status().isUnauthorized());
        me(newToken).andExpect(status().isOk());
        login(PASSWORD).andExpect(status().isUnauthorized());
        login("new-password").andExpect(status().isOk());
    }

    @Test
    void 가입하지_않은_이메일의_재설정은_메일을_보내지_않는다() throws Exception {
        send("/api/auth/password-reset", "{\"email\":\"nobody@example.com\"}").andExpect(status().isOk());
        verify(mailSender, after(300).never()).send(any(SimpleMailMessage.class));
    }

    @Test
    void 처음_쓰는_구글_계정은_약관에_동의해야_가입된다() throws Exception {
        google("g-1", "g@example.com");
        social(false).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("TERMS_REQUIRED"));
        assertThat(count("member")).isZero();
        me(read(social(true), "$.token")).andExpect(jsonPath("$.name").value("홍길동"))
                .andExpect(jsonPath("$.providers[0]").value("GOOGLE"));
        social(false).andExpect(status().isOk());
        assertThat(count("member")).isEqualTo(1);
    }

    @Test
    void 다른_방법으로_가입한_이메일이면_기존_방법을_안내한다() throws Exception {
        join();
        google("g-1", EMAIL);
        social(true).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ACCOUNT_EXISTS"))
                .andExpect(jsonPath("$.providers[0]").value("EMAIL"));
    }

    @Test
    void 클라이언트_ID가_없으면_소셜_로그인을_막는다() throws Exception {
        social(true).andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("PROVIDER_UNAVAILABLE"));
    }

    @Test
    void 로그아웃과_탈퇴를_하면_토큰을_쓸_수_없다() throws Exception {
        String first = join();
        String second = read(login(PASSWORD), "$.token");
        mvc.perform(post("/api/auth/logout").header("Authorization", "Bearer " + first)).andExpect(status().isNoContent());
        me(first).andExpect(status().isUnauthorized());

        mvc.perform(delete("/api/me").header("Authorization", "Bearer " + second)).andExpect(status().isNoContent());
        me(second).andExpect(status().isUnauthorized());
        assertThat(count("member") + count("login_identity") + count("member_session") + count("category")).isZero();
    }

    @Test
    void 기한이_지난_토큰은_쓸_수_없다() throws Exception {
        String token = join();
        jdbc.sql("UPDATE member_session SET expires_at = '2020-01-01'").update();
        me(token).andExpect(status().isUnauthorized());
    }

    @Test
    void 로그인_방법을_연결하면_둘_다_같은_회원으로_로그인된다() throws Exception {
        String token = join();
        google("g-1", "other@example.com");
        as(token, "/api/me/identities/google", ID_TOKEN).andExpect(status().isNoContent());
        as(token, "/api/me/identities/google", ID_TOKEN).andExpect(jsonPath("$.code").value("ALREADY_LINKED"));
        me(read(social(false), "$.token")).andExpect(jsonPath("$.email").value(EMAIL))
                .andExpect(jsonPath("$.providers.length()").value(2));

        unlink(token, "email").andExpect(status().isNoContent());
        login(PASSWORD).andExpect(status().isUnauthorized());
        unlink(token, "google").andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("LAST_IDENTITY"));
        unlink(token, "email").andExpect(status().isNotFound());
    }

    @Test
    void 다른_회원의_구글_계정은_연결할_수_없다() throws Exception {
        google("g-1", "g@example.com");
        social(true).andExpect(status().isOk());
        as(join(), "/api/me/identities/google", ID_TOKEN).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("IDENTITY_IN_USE"));
    }

    @Test
    void 본인을_확인한_지_오래되면_다시_확인해야_바꿀_수_있다() throws Exception {
        String token = join();
        google("g-1", "g@example.com");
        String other = read(login(PASSWORD), "$.token");
        jdbc.sql("UPDATE member_session SET verified_at = '2020-01-01'").update();
        as(token, "/api/me/identities/google", ID_TOKEN).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("VERIFY_REQUIRED"));
        as(token, "/api/me/identities/email", EMAIL_BODY).andExpect(status().isForbidden());
        unlink(token, "email").andExpect(status().isForbidden());

        as(token, "/api/me/identities/email/verify", "{\"password\":\"wrong-password\"}").andExpect(status().isBadRequest());
        as(token, "/api/me/identities/google/verify", ID_TOKEN).andExpect(status().isBadRequest());
        as(token, "/api/me/identities/google", ID_TOKEN).andExpect(status().isForbidden());
        as(token, "/api/me/identities/email/verify", "{\"password\":\"correct-horse\"}").andExpect(status().isNoContent());
        as(other, "/api/me/identities/google", ID_TOKEN).andExpect(status().isForbidden());
        as(token, "/api/me/identities/google", ID_TOKEN).andExpect(status().isNoContent());

        as(other, "/api/me/identities/google/verify", ID_TOKEN).andExpect(status().isNoContent());
        unlink(other, "email").andExpect(status().isNoContent());
    }

    @Test
    void 본인_확인도_비밀번호를_열_번_틀리면_잠긴다() throws Exception {
        String token = join();
        for (int i = 0; i < 10; i++) {
            as(token, "/api/me/identities/email/verify", "{\"password\":\"wrong-password\"}");
        }
        as(token, "/api/me/identities/email/verify", "{\"password\":\"correct-horse\"}").andExpect(status().isBadRequest());
    }

    @Test
    void 이메일을_연결하면_그_이메일로_로그인하고_새로_가입할_수는_없다() throws Exception {
        google("g-1", null);
        String token = read(social(true), "$.token");
        String requestId = read(as(token, "/api/me/identities/email", EMAIL_BODY), "$.requestId");
        String body = "{\"requestId\":\"%s\",\"code\":\"%s\"}".formatted(requestId, mailedCode());
        send("/api/auth/signup/confirm", body).andExpect(status().isBadRequest());
        as(token, "/api/me/identities/email/confirm", body).andExpect(status().isNoContent());
        me(read(login(PASSWORD), "$.token")).andExpect(jsonPath("$.email").value(EMAIL))
                .andExpect(jsonPath("$.providers.length()").value(2));

        jdbc.sql("UPDATE member SET email = 'account@example.com'").update();
        Mockito.clearInvocations(mailSender);
        requestSignup(EMAIL);
        assertThat(lastMail().getSubject()).contains("이미 가입한");
        google("g-2", EMAIL);
        social(true).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ACCOUNT_EXISTS"));
    }

    @Test
    void 다른_회원의_이메일이나_요청은_연결할_수_없다() throws Exception {
        String owner = join();
        google("g-1", "g@example.com");
        String token = read(social(true), "$.token");
        as(token, "/api/me/identities/email", EMAIL_BODY).andExpect(status().isOk());
        assertThat(lastMail().getSubject()).contains("이미 다른 계정");
        Mockito.clearInvocations(mailSender);

        String requestId = read(as(token, "/api/me/identities/email",
                "{\"email\":\"new@example.com\",\"password\":\"correct-horse\"}"), "$.requestId");
        String body = "{\"requestId\":\"%s\",\"code\":\"%s\"}".formatted(requestId, mailedCode());
        as(owner, "/api/me/identities/email/confirm", body).andExpect(status().isBadRequest());
    }

    private ResultActions as(String token, String path, String body) throws Exception {
        return mvc.perform(post(path).remoteAddress(address).header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions unlink(String token, String provider) throws Exception {
        return mvc.perform(delete("/api/me/identities/" + provider).remoteAddress(address).header("Authorization", "Bearer " + token));
    }

    private String join() throws Exception {
        String token = confirm(requestSignup(EMAIL), mailedCode());
        Mockito.clearInvocations(mailSender);
        return token;
    }

    private String requestSignup(String email) throws Exception {
        return read(send("/api/auth/signup", "{\"email\":\"%s\",\"password\":\"%s\",\"agreedToTerms\":true}"
                .formatted(email, PASSWORD)), "$.requestId");
    }

    private String confirm(String requestId, String code) throws Exception {
        return read(confirmRequest(requestId, code), "$.token");
    }

    private ResultActions confirmRequest(String requestId, String code) throws Exception {
        return send("/api/auth/signup/confirm", "{\"requestId\":\"%s\",\"code\":\"%s\"}".formatted(requestId, code));
    }

    private ResultActions login(String password) throws Exception {
        return send("/api/auth/login", "{\"email\":\"me@example.com\",\"password\":\"%s\"}".formatted(password));
    }

    private void google(String subject, String email) {
        doReturn(new SocialProfile(subject, email)).when(socialTokens).verify(eq(Provider.GOOGLE), any());
    }

    private ResultActions social(boolean agreed) throws Exception {
        return send("/api/auth/google", "{\"idToken\":\"token\",\"name\":\"홍길동\",\"agreedToTerms\":%s}".formatted(agreed));
    }

    private ResultActions me(String token) throws Exception {
        return mvc.perform(get("/api/me").header("Authorization", "Bearer " + token));
    }

    private ResultActions send(String path, String body) throws Exception {
        return mvc.perform(post(path).remoteAddress(address).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private static String read(ResultActions result, String path) throws Exception {
        return JsonPath.read(result.andExpect(status().isOk()).andReturn().getResponse().getContentAsString(), path);
    }

    private String mailedCode() {
        Matcher matcher = Pattern.compile("[0-9]{6}").matcher(lastMail().getText());
        assertThat(matcher.find()).isTrue();
        return matcher.group();
    }

    private SimpleMailMessage lastMail() {
        ArgumentCaptor<SimpleMailMessage> mail = ArgumentCaptor.captor();
        verify(mailSender, timeout(3000)).send(mail.capture());
        return mail.getValue();
    }

    private int count(String table) {
        return jdbc.sql("SELECT COUNT(*) FROM " + table).query(Integer.class).single();
    }
}
