package com.mytime.member;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
public class Category {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long memberId;

    private String name;

    @JdbcTypeCode(SqlTypes.CHAR)
    private String color;

    private int sortOrder;

    protected Category() {
    }

    public Category(Long memberId, String name, String color, int sortOrder) {
        this.memberId = memberId;
        this.name = name;
        this.color = color;
        this.sortOrder = sortOrder;
    }

    void change(String name, String color) {
        this.name = name;
        this.color = color;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getColor() {
        return color;
    }

    public int getSortOrder() {
        return sortOrder;
    }
}
