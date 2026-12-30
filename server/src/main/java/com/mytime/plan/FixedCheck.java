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

/** 고정 일정의 하루치 완료 표시. */
@Entity
class FixedCheck {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long memberId;

    private Long fixedScheduleId;

    private LocalDate plannerDate;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private PlanStatus status;

    protected FixedCheck() {
    }

    FixedCheck(Long memberId, Long fixedScheduleId, LocalDate plannerDate) {
        this.memberId = memberId;
        this.fixedScheduleId = fixedScheduleId;
        this.plannerDate = plannerDate;
    }

    void mark(PlanStatus status) {
        this.status = status;
    }

    void moveTo(Long fixedScheduleId) {
        this.fixedScheduleId = fixedScheduleId;
    }

    Long getFixedScheduleId() {
        return fixedScheduleId;
    }

    LocalDate getPlannerDate() {
        return plannerDate;
    }

    PlanStatus getStatus() {
        return status;
    }
}
