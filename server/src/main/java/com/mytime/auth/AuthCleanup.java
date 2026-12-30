package com.mytime.auth;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 만료된 로그인과 하루가 지난 확인 번호를 지운다. */
@Component
class AuthCleanup {

    private final AuthService auth;
    private final SessionService sessions;

    AuthCleanup(AuthService auth, SessionService sessions) {
        this.auth = auth;
        this.sessions = sessions;
    }

    @Scheduled(cron = "0 30 4 * * *", zone = "Asia/Seoul")
    void run() {
        auth.deleteOldCodes();
        sessions.deleteExpired();
    }
}
