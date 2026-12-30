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

/** 실제로 보낸 시간. */
@Entity
class DoRecord {

    /** OTHER는 계획에 없던 일로, 가용 시간에 했다면 새는 시간이 된다. */
    enum Kind {
        TODO, FIXED, OTHER
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long memberId;

    private Long planBlockId;

    private Long categoryId;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private Kind kind;

    private String title;

    private LocalDate plannerDate;

    @JdbcTypeCode(SqlTypes.SMALLINT)
    private int startMinute;

    @JdbcTypeCode(SqlTypes.SMALLINT)
    private int endMinute;

    protected DoRecord() {
    }

    DoRecord(Long memberId, Long planBlockId) {
        this.memberId = memberId;
        this.planBlockId = planBlockId;
    }

    void change(String title, Kind kind, Long categoryId, LocalDate plannerDate, TimeRange time) {
        this.title = title;
        this.kind = kind;
        this.categoryId = kind == Kind.TODO ? categoryId : null;
        this.plannerDate = plannerDate;
        this.startMinute = time.startMinute();
        this.endMinute = time.endMinute();
    }

    TimeRange time() {
        return new TimeRange(startMinute, endMinute);
    }

    Long getId() {
        return id;
    }

    Long getCategoryId() {
        return categoryId;
    }

    Kind getKind() {
        return kind;
    }

    String getTitle() {
        return title;
    }

    LocalDate getPlannerDate() {
        return plannerDate;
    }
}
