package com.mytime.common;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * MyTime의 하루는 새벽 3시에 시작한다. 시각은 플래너 날짜와 그날 새벽 3시부터 지난 분으로 저장한다.
 * 앱의 planner-day.ts와 같은 규칙이다.
 */
public final class PlannerDay {

    public static final LocalTime START = LocalTime.of(3, 0);
    public static final int MINUTES = 24 * 60;

    private PlannerDay() {
    }

    public static LocalDate dateOf(LocalDateTime dateTime) {
        return dateTime.minusHours(START.getHour()).toLocalDate();
    }

    public static int offsetOf(LocalTime time) {
        return Math.floorMod(time.toSecondOfDay() / 60 - START.toSecondOfDay() / 60, MINUTES);
    }

    /** offset이 1440이면 다음 날 새벽 3시를 돌려준다. */
    public static LocalDateTime toDateTime(LocalDate plannerDate, int offset) {
        return plannerDate.atTime(START).plusMinutes(offset);
    }
}
