package com.mytime.plan;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.time.LocalDate;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** 하루 또는 한 주의 회고. */
@Entity
class Reflection {

    enum Period {
        DAY, WEEK
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long memberId;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private Period period;

    private LocalDate startDate;

    @JdbcTypeCode(SqlTypes.LONGVARCHAR)
    private String content;

    protected Reflection() {
    }

    Reflection(Long memberId, Period period, LocalDate startDate) {
        this.memberId = memberId;
        this.period = period;
        this.startDate = startDate;
    }

    void write(String content) {
        this.content = content;
    }

    Period getPeriod() {
        return period;
    }

    LocalDate getStartDate() {
        return startDate;
    }

    String getContent() {
        return content;
    }
}
