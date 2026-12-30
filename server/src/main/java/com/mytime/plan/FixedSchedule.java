package com.mytime.plan;

import com.mytime.common.TimeRange;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.time.LocalDate;
import java.util.Objects;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** 매주 반복하는 일정은 요일마다 한 줄, 한 번만 있는 일정은 날짜로 저장한다. */
@Entity
class FixedSchedule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long memberId;

    private String title;

    @JdbcTypeCode(SqlTypes.TINYINT)
    private Integer dayOfWeek;

    private LocalDate scheduleDate;

    @JdbcTypeCode(SqlTypes.SMALLINT)
    private int startMinute;

    @JdbcTypeCode(SqlTypes.SMALLINT)
    private int endMinute;

    private LocalDate validFrom;

    private LocalDate validUntil;

    private String externalEventId;

    protected FixedSchedule() {
    }

    private FixedSchedule(Long memberId, String title, Integer dayOfWeek, LocalDate scheduleDate, TimeRange time) {
        this.memberId = memberId;
        this.title = title;
        this.dayOfWeek = dayOfWeek;
        this.scheduleDate = scheduleDate;
        this.startMinute = time.startMinute();
        this.endMinute = time.endMinute();
    }

    static FixedSchedule weekly(Long memberId, String title, int dayOfWeek, TimeRange time, LocalDate from) {
        FixedSchedule fixed = new FixedSchedule(memberId, title, dayOfWeek, null, time);
        fixed.validFrom = from;
        return fixed;
    }

    static FixedSchedule once(Long memberId, String title, LocalDate date, TimeRange time) {
        return new FixedSchedule(memberId, title, null, date, time);
    }

    void linkTo(String externalEventId) {
        this.externalEventId = externalEventId;
    }

    /** 캘린더에서 바뀐 내용을 다시 가져온다. */
    void update(String title, LocalDate date, TimeRange time) {
        this.title = title;
        this.scheduleDate = date;
        this.startMinute = time.startMinute();
        this.endMinute = time.endMinute();
    }

    boolean isOn(LocalDate date) {
        return scheduleDate != null ? scheduleDate.equals(date)
                : dayOfWeek == date.getDayOfWeek().getValue()
                        && (validFrom == null || !date.isBefore(validFrom))
                        && (validUntil == null || !date.isAfter(validUntil));
    }

    boolean isWeekly() {
        return scheduleDate == null;
    }

    boolean isEnded() {
        return validUntil != null;
    }

    /** 이번 주 전에도 있던 반복 일정인지. 그렇다면 지우지 않고 지난주까지로 끝낸다. */
    boolean startedBefore(LocalDate week) {
        return isWeekly() && (validFrom == null || validFrom.isBefore(week));
    }

    void endBefore(LocalDate week) {
        validUntil = week.minusDays(1);
    }

    /** 이 기간에 하루라도 있는지. */
    boolean isWithin(LocalDate first, LocalDate last) {
        return isWeekly()
                ? (validFrom == null || !validFrom.isAfter(last)) && (validUntil == null || !validUntil.isBefore(first))
                : !scheduleDate.isBefore(first) && !scheduleDate.isAfter(last);
    }

    /** 고친 뒤에도 완료 표시를 이어받을 같은 요일의 일정인지. */
    boolean isSameDayAs(FixedSchedule other) {
        return Objects.equals(dayOfWeek, other.dayOfWeek)
                && Objects.equals(scheduleDate, other.scheduleDate);
    }

    /** 같은 날에 함께 있을 수 있고 시간이 겹치는지 본다. */
    boolean conflictsWith(FixedSchedule other) {
        boolean sameDay = scheduleDate != null ? other.isOn(scheduleDate)
                : other.scheduleDate != null ? isOn(other.scheduleDate)
                : dayOfWeek.equals(other.dayOfWeek);
        return sameDay && time().overlaps(other.time());
    }

    TimeRange time() {
        return new TimeRange(startMinute, endMinute);
    }

    Long getId() {
        return id;
    }

    String getTitle() {
        return title;
    }

    Integer getDayOfWeek() {
        return dayOfWeek;
    }

    LocalDate getScheduleDate() {
        return scheduleDate;
    }

    String getExternalEventId() {
        return externalEventId;
    }

    LocalDate getValidFrom() {
        return validFrom;
    }

    LocalDate getValidUntil() {
        return validUntil;
    }
}
