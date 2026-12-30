package com.mytime.plan;

import com.mytime.auth.CurrentMember;
import com.mytime.common.TimeRange;
import com.mytime.plan.PlanService.CalendarEvent;
import com.mytime.plan.PlanService.PeriodView;
import com.mytime.plan.PlanService.TodoInput;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
class PlanController {

    private static final String TITLE = "이름을 입력해 주세요.";
    private static final String TITLE_LENGTH = "이름은 100자까지 쓸 수 있어요.";
    private static final String COUNT = "횟수는 1번에서 20번 사이로 정해 주세요.";
    private static final String MINUTES = "소요 시간은 10분에서 12시간 사이로 정해 주세요.";
    private static final String DATE = "날짜를 골라 주세요.";
    private static final String DAYS = "요일을 골라 주세요.";

    record TodoRequest(
            @NotBlank(message = TITLE) @Size(max = 100, message = TITLE_LENGTH) String title,
            Long categoryId,
            boolean important,
            @Min(value = 1, message = COUNT) @Max(value = 20, message = COUNT) int targetCount,
            @Min(value = 10, message = MINUTES) @Max(value = 720, message = MINUTES) Integer estimatedMinutes) {

        @AssertTrue(message = "소요 시간은 10분 단위로 정해 주세요.")
        boolean isEstimatedByStep() {
            return estimatedMinutes == null || estimatedMinutes % TimeRange.STEP == 0;
        }

        TodoInput toInput() {
            return new TodoInput(title, categoryId, important, targetCount, estimatedMinutes);
        }
    }

    /** daysOfWeek(매주 반복)와 date(한 번만) 가운데 하나만 보낸다. */
    record FixedRequest(
            @NotBlank(message = TITLE) @Size(max = 100, message = TITLE_LENGTH) String title,
            List<@NotNull(message = DAYS) @Min(value = 1, message = DAYS) @Max(value = 7, message = DAYS) Integer> daysOfWeek,
            LocalDate date,
            int startMinute,
            int endMinute,
            List<@NotNull Long> replaceIds) {

        @AssertTrue(message = DAYS)
        boolean isDayChosen() {
            return (date == null) != (daysOfWeek == null || daysOfWeek.isEmpty());
        }
    }

    record EventRequest(
            @NotBlank @Size(max = 1040) @Pattern(regexp = "\\p{ASCII}+") String externalId,
            @NotBlank(message = TITLE) @Size(max = 100, message = TITLE_LENGTH) String title,
            @NotNull(message = DATE) LocalDate date,
            int startMinute,
            int endMinute) {
    }

    record ImportRequest(@NotEmpty @Size(max = 200) List<@NotNull @Valid EventRequest> events) {
    }

    record Imported(List<String> skipped) {
    }

    record PlaceRequest(@NotNull Long todoId, @NotNull(message = DATE) LocalDate date, int startMinute, int endMinute) {
    }

    record MoveRequest(@NotNull(message = DATE) LocalDate date, int startMinute, int endMinute) {
    }

    record StatusRequest(@NotNull(message = "완료 여부를 골라 주세요.") PlanStatus status) {
    }

    record Created(Long id) {
    }

    private final PlanService plans;

    PlanController(PlanService plans) {
        this.plans = plans;
    }

    @GetMapping("/weeks/{startDate}")
    PeriodView week(@CurrentMember Long memberId, @PathVariable LocalDate startDate) {
        return plans.period(memberId, startDate, startDate.plusDays(6));
    }

    @GetMapping("/months/{month}")
    PeriodView month(@CurrentMember Long memberId, @PathVariable YearMonth month) {
        return plans.period(memberId, month.atDay(1), month.atEndOfMonth());
    }

    /** week는 그 주에 속한 아무 날짜나 된다. */
    @PostMapping("/todos")
    Created addTodo(@CurrentMember Long memberId, @RequestParam LocalDate week, @Valid @RequestBody TodoRequest request) {
        return new Created(plans.addTodo(memberId, week, request.toInput()));
    }

    @PutMapping("/todos/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void changeTodo(@CurrentMember Long memberId, @PathVariable Long id, @Valid @RequestBody TodoRequest request) {
        plans.changeTodo(memberId, id, request.toInput());
    }

    @DeleteMapping("/todos/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void removeTodo(@CurrentMember Long memberId, @PathVariable Long id) {
        plans.removeTodo(memberId, id);
    }

    @PostMapping("/todos/{id}/defer")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deferTodo(@CurrentMember Long memberId, @PathVariable Long id) {
        plans.deferTodo(memberId, id);
    }

    @PostMapping("/fixed-schedules")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void saveFixed(@CurrentMember Long memberId, @Valid @RequestBody FixedRequest request) {
        plans.saveFixed(memberId, request.replaceIds() == null ? List.of() : request.replaceIds(), request.title(),
                request.daysOfWeek(), request.date(), new TimeRange(request.startMinute(), request.endMinute()));
    }

    @DeleteMapping("/fixed-schedules")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void removeFixed(@CurrentMember Long memberId, @RequestParam List<Long> ids) {
        plans.removeFixed(memberId, ids);
    }

    @PostMapping("/fixed-schedules/import")
    Imported importEvents(@CurrentMember Long memberId, @Valid @RequestBody ImportRequest request) {
        return new Imported(plans.importEvents(memberId, request.events().stream()
                .map(event -> new CalendarEvent(event.externalId(), event.title(), event.date(),
                        new TimeRange(event.startMinute(), event.endMinute())))
                .toList()));
    }

    @PutMapping("/fixed-schedules/{id}/checks/{date}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void markFixed(@CurrentMember Long memberId, @PathVariable Long id, @PathVariable LocalDate date,
            @Valid @RequestBody StatusRequest request) {
        plans.markFixed(memberId, id, date, request.status());
    }

    @PutMapping("/plan-blocks/{id}/status")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void markBlock(@CurrentMember Long memberId, @PathVariable Long id, @Valid @RequestBody StatusRequest request) {
        plans.markBlock(memberId, id, request.status());
    }

    @PostMapping("/plan-blocks")
    Created place(@CurrentMember Long memberId, @Valid @RequestBody PlaceRequest request) {
        return new Created(plans.place(memberId, request.todoId(), request.date(),
                new TimeRange(request.startMinute(), request.endMinute())));
    }

    @PutMapping("/plan-blocks/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void move(@CurrentMember Long memberId, @PathVariable Long id, @Valid @RequestBody MoveRequest request) {
        plans.move(memberId, id, request.date(), new TimeRange(request.startMinute(), request.endMinute()));
    }

    @DeleteMapping("/plan-blocks/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void unplace(@CurrentMember Long memberId, @PathVariable Long id) {
        plans.unplace(memberId, id);
    }
}
