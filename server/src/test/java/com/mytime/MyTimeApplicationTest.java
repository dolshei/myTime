package com.mytime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.mysql.MySQLContainer;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class MyTimeApplicationTest {

    @TestConfiguration
    static class Containers {
        @Bean
        @ServiceConnection
        MySQLContainer mysql() {
            return new MySQLContainer("mysql:8.4");
        }
    }

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    @Test
    void 상태_확인만_로그인_없이_열려_있다() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
        mvc.perform(get("/api/todos")).andExpect(status().isUnauthorized());
    }

    @Test
    void 종료가_시작보다_빠른_기록은_데이터베이스도_거부한다() {
        insertMember();
        insertRecord(1140, 1290);
        assertThatThrownBy(() -> insertRecord(1290, 1140)).isInstanceOf(DataAccessException.class);
    }

    @Test
    void 회원을_지우면_기록도_함께_지워진다() {
        insertMember();
        insertRecord(1140, 1290);
        jdbc.sql("DELETE FROM member WHERE id = 1").update();
        assertThat(jdbc.sql("SELECT COUNT(*) FROM do_record").query(Integer.class).single()).isZero();
    }

    private void insertMember() {
        jdbc.sql("INSERT INTO member (id, name) VALUES (1, '테스트')").update();
    }

    private void insertRecord(int start, int end) {
        jdbc.sql("""
                INSERT INTO do_record (member_id, title, planner_date, start_minute, end_minute)
                VALUES (1, '유튜브', '2026-12-30', ?, ?)
                """).params(start, end).update();
    }
}
