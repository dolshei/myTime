package com.mytime.plan;

import com.mytime.common.TimeRange;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.time.LocalDate;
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

    static FixedSchedule weekly(Long memberId, String title, int dayOfWeek, TimeRange time) {
        return new FixedSchedule(memberId, title, dayOfWeek, null, time);
    }

    static FixedSchedule once(Long memberId, String title, LocalDate date, TimeRange time) {
        return new FixedSchedule(memberId, title, null, date, time);
    }

    boolean isOn(LocalDate date) {
        return scheduleDate != null ? scheduleDate.equals(date) : dayOfWeek == date.getDayOfWeek().getValue();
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
}
