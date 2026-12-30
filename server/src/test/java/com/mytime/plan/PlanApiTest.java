package com.mytime.plan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;

class PlanApiTest extends PlanTestSupport {

    @Test
    void 할_일을_배치하면_횟수를_센다() throws Exception {
        int todo = addTodo("AI 강의", 2);
        place(todo, "2026-12-29", 1020, 1080).andExpect(status().isOk());
        send("GET", WEEK).andExpect(jsonPath("$.todos[0].placedCount").value(1))
                .andExpect(jsonPath("$.todos[0].doneCount").value(0))
                .andExpect(jsonPath("$.blocks[0].title").value("AI 강의"))
                .andExpect(jsonPath("$.blocks[0].date").value("2026-12-29"));
        place(todo, "2026-12-30", 1020, 1080).andExpect(status().isOk());
        place(todo, "2026-12-31", 1020, 1080).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ALREADY_PLACED"));
    }

    @Test
    void 겹치는_시간에는_배치할_수_없다() throws Exception {
        saveFixed("저녁", "[1,2,3]", 960, 1020).andExpect(status().isNoContent());
        int todo = addTodo("AI 강의", 3);
        place(todo, "2026-12-29", 1010, 1070).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("'저녁' 일정과 시간이 겹쳐요."));
        // 목요일에는 저녁이 없고, 맞닿은 시간은 겹치지 않는다.
        place(todo, "2026-12-31", 1010, 1070).andExpect(status().isOk());
        int block = id(place(todo, "2026-12-29", 1020, 1080));
        place(todo, "2026-12-29", 1070, 1130).andExpect(status().isConflict());

        send("PUT", "/api/plan-blocks/" + block, "{\"date\":\"2026-12-29\",\"startMinute\":1050,\"endMinute\":1110}")
                .andExpect(status().isNoContent());
        send("PUT", "/api/plan-blocks/" + block, "{\"date\":\"2026-12-29\",\"startMinute\":1000,\"endMinute\":1060}")
                .andExpect(status().isConflict());
        send("DELETE", "/api/plan-blocks/" + block).andExpect(status().isNoContent());
        send("GET", WEEK).andExpect(jsonPath("$.blocks", hasSize(1)));
    }

    @Test
    void 잘못된_시간과_다른_주의_날짜를_거부한다() throws Exception {
        int todo = addTodo("AI 강의", 1);
        place(todo, "2026-12-29", 1080, 1020).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("종료 시각은 시작 시각보다 늦어야 해요."));
        place(todo, "2026-12-29", 1025, 1080).andExpect(status().isBadRequest());
        place(todo, "2027-01-04", 1020, 1080).andExpect(status().isBadRequest());
    }

    @Test
    void 고정_일정은_서로_겹치거나_앞으로의_계획과_겹칠_수_없다() throws Exception {
        saveFixed("업무", "[1,2,3,4,5]", 360, 900).andExpect(status().isNoContent());
        saveFixed("회의", "[5,6]", 840, 960).andExpect(status().isConflict());
        saveOnce("병원", "2026-12-31", 600, 660).andExpect(status().isConflict());
        saveOnce("병원", "2027-01-02", 600, 660).andExpect(status().isNoContent());
        saveFixed("등산", "[6]", 600, 900).andExpect(status().isConflict());

        int todo = addTodo("AI 강의", 2);
        place(todo, "2026-12-28", 1020, 1080).andExpect(status().isOk());
        place(todo, "2026-12-31", 1020, 1080).andExpect(status().isOk());
        saveFixed("수업", "[4]", 1020, 1080).andExpect(status().isConflict());
        // 월요일은 이미 지났으므로 지난 계획과 겹쳐도 된다.
        saveFixed("수업", "[1]", 1020, 1080).andExpect(status().isNoContent());
    }

    @Test
    void 고정_일정을_고치면_이전_일정을_대신한다() throws Exception {
        saveFixed("업무", "[1,2]", 360, 900);
        String week = body(send("GET", WEEK));
        String ids = JsonPath.read(week, "$.fixed[*].id").toString();
        send("POST", "/api/fixed-schedules", ("{\"title\":\"근무\",\"daysOfWeek\":[2,3],\"startMinute\":420,"
                + "\"endMinute\":900,\"replaceIds\":%s}").formatted(ids)).andExpect(status().isNoContent());
        send("GET", WEEK).andExpect(jsonPath("$.fixed", hasSize(2)))
                .andExpect(jsonPath("$.fixed[0].title").value("근무"))
                .andExpect(jsonPath("$.fixed[0].dayOfWeek").value(2));
    }

    @Test
    void 한_번만_있는_일정은_그_주에만_나온다() throws Exception {
        saveOnce("병원", "2027-01-02", 600, 660);
        send("GET", WEEK).andExpect(jsonPath("$.fixed", hasSize(1)));
        send("GET", "/api/weeks/2027-01-04").andExpect(jsonPath("$.fixed", hasSize(0)));
        send("POST", "/api/fixed-schedules", "{\"title\":\"병원\",\"startMinute\":600,\"endMinute\":660}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail").value("요일을 골라 주세요."));
    }

    @Test
    void 남은_횟수만_다음_주로_미룬다() throws Exception {
        int todo = addTodo("영어", 3);
        place(todo, "2026-12-29", 1020, 1080);
        send("POST", "/api/todos/" + todo + "/defer").andExpect(status().isNoContent());
        send("GET", WEEK).andExpect(jsonPath("$.todos[0].targetCount").value(1));
        send("GET", "/api/weeks/2027-01-04").andExpect(jsonPath("$.todos[0].title").value("영어"))
                .andExpect(jsonPath("$.todos[0].targetCount").value(2));
        send("POST", "/api/todos/" + todo + "/defer").andExpect(status().isConflict());
    }

    @Test
    void 할_일을_고치면_배치한_시간의_이름도_바뀐다() throws Exception {
        int todo = addTodo("영어", 2);
        place(todo, "2026-12-29", 1020, 1080);
        place(todo, "2026-12-30", 1020, 1080);
        send("PUT", "/api/todos/" + todo, "{\"title\":\"영어 인강\",\"important\":false,\"targetCount\":1}").andExpect(status().isConflict());
        send("PUT", "/api/todos/" + todo, "{\"title\":\"영어 인강\",\"important\":true,\"targetCount\":2}")
                .andExpect(status().isNoContent());
        send("GET", WEEK).andExpect(jsonPath("$.blocks[0].title").value("영어 인강"))
                .andExpect(jsonPath("$.todos[0].important").value(true));
        send("DELETE", "/api/todos/" + todo).andExpect(status().isNoContent());
        send("GET", WEEK).andExpect(jsonPath("$.blocks", hasSize(0)));
    }

    @Test
    void 시작_요일을_바꿔도_이번_주_할_일이_남는다() throws Exception {
        addTodo("영어", 1);
        send("PUT", "/api/me/settings", "{\"sleepStartMinute\":1200,\"sleepEndMinute\":180,\"weekStartDay\":3}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.onboarded").value(true))
                .andExpect(jsonPath("$.sleepStartMinute").value(1200));
        send("GET", "/api/weeks/2026-12-30").andExpect(jsonPath("$.todos", hasSize(1)));
        send("PUT", "/api/me/settings", "{\"sleepStartMinute\":1200,\"sleepEndMinute\":1200,\"weekStartDay\":3}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void 영역을_지워도_할_일은_남는다() throws Exception {
        int category = JsonPath.read(body(send("POST", "/api/categories", "{\"name\":\"가족\",\"color\":\"#FFC9DE\"}")), "$.id");
        send("POST", "/api/categories", "{\"name\":\"가족\",\"color\":\"#FFC9DE\"}").andExpect(status().isConflict());
        send("POST", "/api/todos?week=2026-12-30",
                "{\"title\":\"전화\",\"categoryId\":%d,\"important\":false,\"targetCount\":1}".formatted(category)).andExpect(status().isOk());
        send("PUT", "/api/categories/" + category, "{\"name\":\"우리 가족\",\"color\":\"#FFC9DE\"}").andExpect(status().isOk());
        send("GET", "/api/categories").andExpect(jsonPath("$[3].name").value("우리 가족"));
        send("DELETE", "/api/categories/" + category).andExpect(status().isNoContent());
        send("GET", WEEK).andExpect(jsonPath("$.todos", hasSize(1))).andExpect(jsonPath("$.todos[0].categoryId").isEmpty());
    }

    @Test
    void 다른_회원의_데이터에는_손댈_수_없다() throws Exception {
        int todo = addTodo("영어", 1);
        int block = id(place(todo, "2026-12-29", 1020, 1080));
        saveFixed("업무", "[1]", 360, 900);
        int fixed = JsonPath.read(body(send("GET", WEEK)), "$.fixed[0].id");
        int category = JsonPath.read(body(send("GET", "/api/categories")), "$[0].id");

        token = join("other@example.com");
        send("GET", WEEK).andExpect(jsonPath("$.todos", hasSize(0))).andExpect(jsonPath("$.fixed", hasSize(0)))
                .andExpect(jsonPath("$.blocks", hasSize(0)));
        place(todo, "2026-12-30", 1020, 1080).andExpect(status().isNotFound());
        send("PUT", "/api/todos/" + todo, "{\"title\":\"x\",\"important\":false,\"targetCount\":1}").andExpect(status().isNotFound());
        send("DELETE", "/api/todos/" + todo).andExpect(status().isNotFound());
        send("POST", "/api/todos/" + todo + "/defer").andExpect(status().isNotFound());
        send("DELETE", "/api/plan-blocks/" + block).andExpect(status().isNotFound());
        send("DELETE", "/api/fixed-schedules?ids=" + fixed).andExpect(status().isNotFound());
        send("DELETE", "/api/categories/" + category).andExpect(status().isNotFound());
        send("POST", "/api/todos?week=2026-12-30",
                "{\"title\":\"x\",\"categoryId\":%d,\"important\":false,\"targetCount\":1}".formatted(category)).andExpect(status().isNotFound());
        assertThat(jdbc.sql("SELECT COUNT(*) FROM plan_block").query(Integer.class).single()).isEqualTo(1);
    }

    @Test
    void 반복_일정을_고치거나_지워도_지난주는_그대로다() throws Exception {
        saveFixed("업무", "[1,2]", 360, 900);
        jdbc.sql("UPDATE fixed_schedule SET valid_from = '2026-12-01'").update();
        String ids = JsonPath.read(body(send("GET", WEEK)), "$.fixed[*].id").toString();
        send("POST", "/api/fixed-schedules", ("{\"title\":\"근무\",\"daysOfWeek\":[1],\"startMinute\":420,"
                + "\"endMinute\":900,\"replaceIds\":%s}").formatted(ids)).andExpect(status().isNoContent());
        send("GET", WEEK).andExpect(jsonPath("$.fixed", hasSize(1))).andExpect(jsonPath("$.fixed[0].title").value("근무"));

        String lastWeek = body(send("GET", "/api/weeks/2026-12-21").andExpect(jsonPath("$.fixed", hasSize(2)))
                .andExpect(jsonPath("$.fixed[0].title").value("업무")));
        int ended = JsonPath.read(lastWeek, "$.fixed[0].id");
        send("DELETE", "/api/fixed-schedules?ids=" + ended).andExpect(status().isConflict());

        int current = JsonPath.read(body(send("GET", WEEK)), "$.fixed[0].id");
        send("DELETE", "/api/fixed-schedules?ids=" + current).andExpect(status().isNoContent());
        send("GET", WEEK).andExpect(jsonPath("$.fixed", hasSize(0)));
        send("GET", "/api/weeks/2026-12-21").andExpect(jsonPath("$.fixed", hasSize(2)));
    }

    @Test
    void 완료_표시는_날짜마다_따로_남고_일정을_고쳐도_이어진다() throws Exception {
        saveFixed("업무", "[1,2]", 360, 900);
        int monday = JsonPath.read(body(send("GET", WEEK)), "$.fixed[0].id");
        String path = "/api/fixed-schedules/" + monday + "/checks/2026-12-28";
        send("PUT", path, "{\"status\":\"PARTIAL\"}").andExpect(status().isNoContent());
        send("PUT", path, "{\"status\":\"DONE\"}").andExpect(status().isNoContent());
        send("PUT", "/api/fixed-schedules/" + monday + "/checks/2026-12-29", "{\"status\":\"DONE\"}").andExpect(status().isNotFound());
        send("GET", WEEK).andExpect(jsonPath("$.checks", hasSize(1))).andExpect(jsonPath("$.checks[0].status").value("DONE"));

        send("POST", "/api/fixed-schedules", ("{\"title\":\"근무\",\"daysOfWeek\":[1,2],\"startMinute\":420,"
                + "\"endMinute\":900,\"replaceIds\":[%d]}").formatted(monday)).andExpect(status().isConflict());
        String ids = JsonPath.read(body(send("GET", WEEK)), "$.fixed[*].id").toString();
        send("POST", "/api/fixed-schedules", ("{\"title\":\"근무\",\"daysOfWeek\":[1,2],\"startMinute\":420,"
                + "\"endMinute\":900,\"replaceIds\":%s}").formatted(ids)).andExpect(status().isNoContent());
        String week = body(send("GET", WEEK).andExpect(jsonPath("$.checks", hasSize(1))));
        int moved = JsonPath.read(week, "$.checks[0].fixedId");
        assertThat(moved).isNotEqualTo(monday);
        send("PUT", "/api/fixed-schedules/" + moved + "/checks/2026-12-28", "{\"status\":\"NONE\"}").andExpect(status().isNoContent());
        send("GET", WEEK).andExpect(jsonPath("$.checks", hasSize(0)));
    }

    @Test
    void 캘린더_일정을_가져오고_겹치면_건너뛴다() throws Exception {
        saveFixed("업무", "[2]", 360, 900);
        String path = "/api/fixed-schedules/import";
        send("POST", path, events(event("a", "회의", 600, 660), event("b", "저녁 약속", 960, 1080), event("c", "전화", 1070, 1090)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.skipped", hasSize(2)))
                .andExpect(jsonPath("$.skipped[0]").value("회의")).andExpect(jsonPath("$.skipped[1]").value("전화"));
        send("GET", WEEK).andExpect(jsonPath("$.fixed", hasSize(2))).andExpect(jsonPath("$.fixed[1].externalId").value("b"));

        // 다시 가져오면 새로 만들지 않고 바뀐 시간으로 고친다.
        send("POST", path, events(event("b", "저녁 약속", 1000, 1100))).andExpect(jsonPath("$.skipped", hasSize(0)));
        String week = body(send("GET", WEEK).andExpect(jsonPath("$.fixed", hasSize(2)))
                .andExpect(jsonPath("$.fixed[1].startMinute").value(1000)));

        // 앱에서 직접 고쳐도 연결이 남아 중복으로 가져오지 않는다.
        int id = JsonPath.read(week, "$.fixed[1].id");
        send("POST", "/api/fixed-schedules", ("{\"title\":\"회식\",\"date\":\"2026-12-29\",\"startMinute\":1010,"
                + "\"endMinute\":1100,\"replaceIds\":[%d]}").formatted(id)).andExpect(status().isNoContent());
        send("GET", WEEK).andExpect(jsonPath("$.fixed[1].title").value("회식")).andExpect(jsonPath("$.fixed[1].externalId").value("b"));

        token = join("other@example.com");
        send("POST", path, events(event("b", "남의 일정", 960, 1080))).andExpect(jsonPath("$.skipped", hasSize(0)));
        send("GET", WEEK).andExpect(jsonPath("$.fixed", hasSize(1))).andExpect(jsonPath("$.fixed[0].title").value("남의 일정"));
        send("POST", path, "{\"events\":[]}").andExpect(status().isBadRequest());
    }

    private static String events(String... events) {
        return "{\"events\":[" + String.join(",", events) + "]}";
    }

    private static String event(String id, String title, int start, int end) {
        return "{\"externalId\":\"%s\",\"title\":\"%s\",\"date\":\"2026-12-29\",\"startMinute\":%d,\"endMinute\":%d}"
                .formatted(id, title, start, end);
    }
}
