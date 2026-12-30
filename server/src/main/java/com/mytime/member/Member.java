package com.mytime.member;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.time.Instant;

@Entity
public class Member {

    private static final int MAX_NAME_LENGTH = 50;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 소유가 확인된 이메일만 저장한다. */
    private String email;

    private String name;

    private Instant termsAgreedAt;

    protected Member() {
    }

    public Member(String email, String name, Instant termsAgreedAt) {
        this.email = email;
        this.name = displayName(email, name);
        this.termsAgreedAt = termsAgreedAt;
    }

    private static String displayName(String email, String name) {
        String value = name != null && !name.isBlank() ? name.strip()
                : email != null ? email.substring(0, email.indexOf('@'))
                : "회원";
        return value.length() > MAX_NAME_LENGTH ? value.substring(0, MAX_NAME_LENGTH) : value;
    }

    public Long getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public String getName() {
        return name;
    }
}
