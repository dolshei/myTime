package com.mytime.plan;

import com.mytime.common.TimeRange;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.time.LocalDate;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** 할 일을 배치한 시간. 고정 일정은 여기에 복사하지 않는다. */
@Entity
class PlanBlock {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long memberId;

    private Long todoId;

    private String title;

    private LocalDate plannerDate;

    @JdbcTypeCode(SqlTypes.SMALLINT)
    private int startMinute;

    @JdbcTypeCode(SqlTypes.SMALLINT)
    private int endMinute;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private PlanStatus status = PlanStatus.NONE;

    protected PlanBlock() {
    }

    PlanBlock(Long memberId, Todo todo, LocalDate plannerDate, TimeRange time) {
        this.memberId = memberId;
        this.todoId = todo.getId();
        this.title = todo.getTitle();
        moveTo(plannerDate, time);
    }

    final void moveTo(LocalDate plannerDate, TimeRange time) {
        this.plannerDate = plannerDate;
        this.startMinute = time.startMinute();
        this.endMinute = time.endMinute();
    }

    void mark(PlanStatus status) {
        this.status = status;
    }

    void rename(String title) {
        this.title = title;
    }

    TimeRange time() {
        return new TimeRange(startMinute, endMinute);
    }

    Long getId() {
        return id;
    }

    Long getTodoId() {
        return todoId;
    }

    String getTitle() {
        return title;
    }

    LocalDate getPlannerDate() {
        return plannerDate;
    }

    PlanStatus getStatus() {
        return status;
    }
}
