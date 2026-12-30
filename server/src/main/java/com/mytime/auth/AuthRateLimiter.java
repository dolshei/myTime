package com.mytime.auth;

import com.mytime.common.ApiException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.net.InetAddress;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 한 주소에서 로그인과 가입을 지나치게 되풀이하지 못하게 한다.
 * 통신사가 여러 휴대폰에 같은 주소를 주기도 하므로 넉넉하게 잡는다. 서버가 한 대라 메모리에 센다.
 */
@Component
public class AuthRateLimiter implements HandlerInterceptor {

    static final int LIMIT = 100;
    static final Duration WINDOW = Duration.ofMinutes(10);

    private record Window(Instant start, int count) {
    }

    private final Map<String, Window> windows = new ConcurrentHashMap<>();
    private final Clock clock;

    AuthRateLimiter(Clock clock) {
        this.clock = clock;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        Instant now = clock.instant();
        Window window = windows.compute(keyOf(request.getRemoteAddr()), (key, current) ->
                current == null || isOver(current, now) ? new Window(now, 1) : new Window(current.start(), current.count() + 1));
        if (window.count() > LIMIT) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "TOO_MANY_REQUESTS",
                    "요청이 너무 많아요. 10분 뒤에 다시 시도해 주세요.");
        }
        return true;
    }

    @Scheduled(fixedDelay = 10 * 60 * 1000)
    void forgetOld() {
        Instant now = clock.instant();
        windows.values().removeIf(window -> isOver(window, now));
    }

    private static boolean isOver(Window window, Instant now) {
        return !now.isBefore(window.start().plus(WINDOW));
    }

    /** IPv6는 한 회선이 주소를 여러 개 쓰므로 앞의 64비트로 묶는다. */
    static String keyOf(String address) {
        byte[] bytes = InetAddress.ofLiteral(address).getAddress();
        return HexFormat.of().formatHex(bytes.length == 16 ? Arrays.copyOf(bytes, 8) : bytes);
    }
}
