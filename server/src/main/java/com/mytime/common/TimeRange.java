package com.mytime.common;

/** 하루 안의 시간 구간. 시작은 포함하고 종료는 포함하지 않는다. */
public record TimeRange(int startMinute, int endMinute) {

    public static final int STEP = 10;

    public TimeRange {
        if (startMinute < 0 || endMinute > PlannerDay.MINUTES) {
            throw new InvalidTimeRangeException("하루는 새벽 3시에 끝나요. 새벽 3시 안에 마치도록 맞춰 주세요.");
        }
        if (startMinute >= endMinute) {
            throw new InvalidTimeRangeException("종료 시각은 시작 시각보다 늦어야 해요.");
        }
        if (startMinute % STEP != 0 || endMinute % STEP != 0) {
            throw new InvalidTimeRangeException("시간은 10분 단위로 맞춰 주세요.");
        }
    }

    public int minutes() {
        return endMinute - startMinute;
    }

    public boolean overlaps(TimeRange other) {
        return startMinute < other.endMinute && other.startMinute < endMinute;
    }
}
