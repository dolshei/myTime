package com.mytime.plan;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.time.LocalDate;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
class Todo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long memberId;

    private Long categoryId;

    private String title;

    private LocalDate weekStartDate;

    private boolean important;

    @JdbcTypeCode(SqlTypes.TINYINT)
    private int targetCount;

    @JdbcTypeCode(SqlTypes.SMALLINT)
    private Integer estimatedMinutes;

    protected Todo() {
    }

    Todo(Long memberId, LocalDate weekStartDate) {
        this.memberId = memberId;
        this.weekStartDate = weekStartDate;
    }

    void change(String title, Long categoryId, boolean important, int targetCount, Integer estimatedMinutes) {
        this.title = title;
        this.categoryId = categoryId;
        this.important = important;
        this.targetCount = targetCount;
        this.estimatedMinutes = estimatedMinutes;
    }

    void moveTo(LocalDate weekStartDate) {
        this.weekStartDate = weekStartDate;
    }

    /** 배치하지 못한 횟수만 다음 주의 할 일로 나눈다. */
    Todo splitRest(int placed, LocalDate nextWeek) {
        Todo rest = new Todo(memberId, nextWeek);
        rest.change(title, categoryId, important, targetCount - placed, estimatedMinutes);
        targetCount = placed;
        return rest;
    }

    Long getId() {
        return id;
    }

    Long getCategoryId() {
        return categoryId;
    }

    String getTitle() {
        return title;
    }

    LocalDate getWeekStartDate() {
        return weekStartDate;
    }

    boolean isImportant() {
        return important;
    }

    int getTargetCount() {
        return targetCount;
    }

    Integer getEstimatedMinutes() {
        return estimatedMinutes;
    }
}
