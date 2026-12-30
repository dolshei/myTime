package com.mytime.plan;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.mytime.MySqlTest;
import com.mytime.auth.SessionService;
import com.mytime.member.MemberService;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** 지금은 2026년 12월 30일 수요일 낮 12시(offset 540), 이번 주는 12월 28일 월요일부터다. */
@MySqlTest
@Import(PlanTestSupport.FixedClock.class)
abstract class PlanTestSupport {

    static final String WEEK = "/api/weeks/2026-12-28";

    @TestConfiguration
    static class FixedClock {
        @Bean
        @Primary
        Clock testClock() {
            return Clock.fixed(Instant.parse("2026-12-30T03:00:00Z"), ZoneOffset.UTC);
        }
    }

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    MemberService members;

    @Autowired
    SessionService sessions;

    String token;

    @BeforeEach
    void setUp() {
        jdbc.sql("DELETE FROM member").update();
        token = join("me@example.com");
    }

    String join(String email) {
        return sessions.issue(members.join(email, null, Instant.parse("2026-12-30T03:00:00Z")).getId());
    }

    int addTodo(String title, int count) throws Exception {
        return id(send("POST", "/api/todos?week=2026-12-30",
                "{\"title\":\"%s\",\"important\":false,\"targetCount\":%d,\"estimatedMinutes\":60}".formatted(title, count)));
    }

    ResultActions place(int todo, String date, int start, int end) throws Exception {
        return send("POST", "/api/plan-blocks", "{\"todoId\":%d,\"date\":\"%s\",\"startMinute\":%d,\"endMinute\":%d}"
                .formatted(todo, date, start, end));
    }

    ResultActions saveFixed(String title, String days, int start, int end) throws Exception {
        return send("POST", "/api/fixed-schedules", "{\"title\":\"%s\",\"daysOfWeek\":%s,\"startMinute\":%d,\"endMinute\":%d}"
                .formatted(title, days, start, end));
    }

    ResultActions saveOnce(String title, String date, int start, int end) throws Exception {
        return send("POST", "/api/fixed-schedules", "{\"title\":\"%s\",\"date\":\"%s\",\"startMinute\":%d,\"endMinute\":%d}"
                .formatted(title, date, start, end));
    }

    ResultActions send(String method, String path) throws Exception {
        return mvc.perform(request(HttpMethod.valueOf(method), path).header("Authorization", "Bearer " + token));
    }

    ResultActions send(String method, String path, String body) throws Exception {
        return mvc.perform(request(HttpMethod.valueOf(method), path).header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    static int id(ResultActions result) throws Exception {
        return JsonPath.read(body(result), "$.id");
    }

    static String body(ResultActions result) throws Exception {
        return result.andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }
}
