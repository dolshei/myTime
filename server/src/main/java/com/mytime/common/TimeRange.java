package com.mytime.common;

/** 하루 안의 시간 구간. 시작은 포함하고 종료는 포함하지 않는다. */
public record TimeRange(int startMinute, int endMinute) {

    public static final int STEP = 10;

    public TimeRange {
        if (startMinute < 0 || endMinute > PlannerDay.MINUTES) {
            throw new IllegalArgumentException("시간은 하루 안에 있어야 합니다.");
        }
        if (startMinute >= endMinute) {
            throw new IllegalArgumentException("종료 시각은 시작 시각보다 늦어야 합니다.");
        }
        if (startMinute % STEP != 0 || endMinute % STEP != 0) {
            throw new IllegalArgumentException("시간은 10분 단위여야 합니다.");
        }
    }

    public int minutes() {
        return endMinute - startMinute;
    }

    public boolean overlaps(TimeRange other) {
        return startMinute < other.endMinute && other.startMinute < endMinute;
    }
}
