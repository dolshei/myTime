package com.mytime.member;

import com.mytime.common.PlannerDay;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
public class Member {

    private static final int MAX_NAME_LENGTH = 50;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 소유가 확인된 이메일만 저장한다. */
    private String email;

    private String name;

    private Instant termsAgreedAt;

    private String timeZone = "Asia/Seoul";

    /** 새벽 3시부터 지난 분. 취침이 기상보다 크면 하루의 양 끝에 걸쳐 잔다. 기본은 오전 12시~7시. */
    @JdbcTypeCode(SqlTypes.SMALLINT)
    private int sleepStartMinute = 1260;

    @JdbcTypeCode(SqlTypes.SMALLINT)
    private int sleepEndMinute = 240;

    /** 1=월요일, 7=일요일 */
    @JdbcTypeCode(SqlTypes.TINYINT)
    private int weekStartDay = 1;

    private Instant onboardedAt;

    protected Member() {
    }

    public Member(String email, String name, Instant termsAgreedAt) {
        this.email = email;
        this.name = displayName(email, name);
        this.termsAgreedAt = termsAgreedAt;
    }

    private static String displayName(String email, String name) {
        String value = name != null && !name.isBlank() ? name.strip()
                : email != null ? email.substring(0, email.indexOf('@'))
                : "회원";
        return value.length() > MAX_NAME_LENGTH ? value.substring(0, MAX_NAME_LENGTH) : value;
    }

    /** 이메일 없이 가입한 회원이 이메일을 연결하면 채운다. */
    public void fillEmail(String email) {
        if (this.email == null) {
            this.email = email;
        }
    }

    void changeSettings(int sleepStartMinute, int sleepEndMinute, int weekStartDay, Instant now) {
        this.sleepStartMinute = sleepStartMinute;
        this.sleepEndMinute = sleepEndMinute;
        this.weekStartDay = weekStartDay;
        if (onboardedAt == null) {
            onboardedAt = now;
        }
    }

    /** 회원의 시간대로 본 오늘의 플래너 날짜. */
    public LocalDate today(Instant now) {
        return PlannerDay.dateOf(now(now));
    }

    public LocalDateTime now(Instant now) {
        return LocalDateTime.ofInstant(now, ZoneId.of(timeZone));
    }

    public LocalDate weekStart(LocalDate date) {
        return date.minusDays(Math.floorMod(date.getDayOfWeek().getValue() - weekStartDay, 7));
    }

    public int getSleepStartMinute() {
        return sleepStartMinute;
    }

    public int getSleepEndMinute() {
        return sleepEndMinute;
    }

    public int getWeekStartDay() {
        return weekStartDay;
    }

    public boolean isOnboarded() {
        return onboardedAt != null;
    }

    public Long getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public String getName() {
        return name;
    }
}
