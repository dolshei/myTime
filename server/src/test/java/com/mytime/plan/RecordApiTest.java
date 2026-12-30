package com.mytime.plan;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

class RecordApiTest extends PlanTestSupport {

    @Test
    void 기록을_더하고_고치고_지운다() throws Exception {
        int record = id(add("유튜브", "OTHER", "2026-12-29", 1020, 1140));
        add("영어", "TODO", "2026-12-29", 1130, 1200).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("'유튜브' 기록과 시간이 겹쳐요."));
        add("영어", "TODO", "2026-12-29", 1140, 1200).andExpect(status().isOk());
        send("PUT", "/api/do-records/" + record, body("유튜브", "OTHER", "2026-12-29", 1030, 1100)).andExpect(status().isNoContent());
        send("PUT", "/api/do-records/" + record, body("유튜브", "OTHER", "2026-12-29", 1030, 1150)).andExpect(status().isConflict());
        send("GET", WEEK).andExpect(jsonPath("$.records", hasSize(2))).andExpect(jsonPath("$.records[0].startMinute").value(1030))
                .andExpect(jsonPath("$.records[0].kind").value("OTHER"));
        send("DELETE", "/api/do-records/" + record).andExpect(status().isNoContent());
        send("GET", WEEK).andExpect(jsonPath("$.records", hasSize(1)));
    }

    @Test
    void 끝난_계획만_실제_시간으로_채운다() throws Exception {
        saveFixed("업무", "[3]", 360, 480);
        saveFixed("회의", "[3]", 480, 600);
        int todo = addTodo("영어", 3);
        int missed = id(place(todo, "2026-12-30", 240, 270));
        place(todo, "2026-12-30", 270, 300);
        place(todo, "2026-12-30", 300, 360);
        send("PUT", "/api/plan-blocks/" + missed + "/status", "{\"status\":\"MISSED\"}").andExpect(status().isNoContent());
        add("늦잠", "OTHER", "2026-12-30", 250, 290);

        // 낮 12시이므로 회의(오전 11시~오후 1시)는 아직 끝나지 않았다.
        send("POST", "/api/do-records/fill?date=2026-12-30").andExpect(status().isOk()).andExpect(jsonPath("$.count").value(2));
        send("GET", WEEK).andExpect(jsonPath("$.records", hasSize(3)))
                .andExpect(jsonPath("$.records[1].title").value("영어")).andExpect(jsonPath("$.records[1].kind").value("TODO"))
                .andExpect(jsonPath("$.records[2].title").value("업무")).andExpect(jsonPath("$.records[2].kind").value("FIXED"))
                .andExpect(jsonPath("$.checks", hasSize(1))).andExpect(jsonPath("$.checks[0].status").value("DONE"))
                .andExpect(jsonPath("$.blocks[0].status").value("MISSED")).andExpect(jsonPath("$.blocks[2].status").value("DONE"))
                .andExpect(jsonPath("$.todos[0].doneCount").value(1));
        send("POST", "/api/do-records/fill?date=2026-12-30").andExpect(jsonPath("$.count").value(0));
    }

    @Test
    void 회고를_쓰고_고치고_비운다() throws Exception {
        reflect("DAY", "저녁에 새는 시간이 많다").andExpect(status().isNoContent());
        reflect("DAY", "저녁에 산책하기").andExpect(status().isNoContent());
        reflect("WEEK", "다음 주에는 일찍 자기").andExpect(status().isNoContent());
        send("GET", WEEK).andExpect(jsonPath("$.reflections", hasSize(2)))
                .andExpect(jsonPath("$.reflections[0].content").value("저녁에 산책하기"));
        reflect("DAY", " ").andExpect(status().isNoContent());
        send("GET", WEEK).andExpect(jsonPath("$.reflections", hasSize(1)));
    }

    @Test
    void 한_달을_한꺼번에_불러온다() throws Exception {
        add("유튜브", "OTHER", "2026-12-01", 1020, 1140);
        add("유튜브", "OTHER", "2026-12-31", 1020, 1140);
        add("유튜브", "OTHER", "2027-01-01", 1020, 1140);
        send("GET", "/api/months/2026-12").andExpect(status().isOk()).andExpect(jsonPath("$.records", hasSize(2)))
                .andExpect(jsonPath("$.startDate").value("2026-12-01"));
        send("GET", "/api/months/2027-01").andExpect(jsonPath("$.records", hasSize(1)));
    }

    @Test
    void 다른_회원의_기록에는_손댈_수_없다() throws Exception {
        int record = id(add("유튜브", "OTHER", "2026-12-29", 1020, 1140));
        int block = id(place(addTodo("영어", 1), "2026-12-29", 1020, 1080));
        saveFixed("업무", "[1]", 360, 900);
        int fixed = JsonPath.read(body(send("GET", WEEK)), "$.fixed[0].id");
        reflect("DAY", "비밀");

        token = join("other@example.com");
        send("GET", WEEK).andExpect(jsonPath("$.records", hasSize(0))).andExpect(jsonPath("$.reflections", hasSize(0)));
        send("PUT", "/api/do-records/" + record, body("x", "OTHER", "2026-12-29", 1020, 1140)).andExpect(status().isNotFound());
        send("DELETE", "/api/do-records/" + record).andExpect(status().isNotFound());
        send("PUT", "/api/plan-blocks/" + block + "/status", "{\"status\":\"DONE\"}").andExpect(status().isNotFound());
        send("PUT", "/api/fixed-schedules/" + fixed + "/checks/2026-12-28", "{\"status\":\"DONE\"}").andExpect(status().isNotFound());
    }

    private ResultActions add(String title, String kind, String date, int start, int end) throws Exception {
        return send("POST", "/api/do-records", body(title, kind, date, start, end));
    }

    private ResultActions reflect(String period, String content) throws Exception {
        return send("PUT", "/api/reflections",
                "{\"period\":\"%s\",\"startDate\":\"2026-12-28\",\"content\":\"%s\"}".formatted(period, content));
    }

    private static String body(String title, String kind, String date, int start, int end) {
        return "{\"title\":\"%s\",\"kind\":\"%s\",\"date\":\"%s\",\"startMinute\":%d,\"endMinute\":%d}"
                .formatted(title, kind, date, start, end);
    }
}
