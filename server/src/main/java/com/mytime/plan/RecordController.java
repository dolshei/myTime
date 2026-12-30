package com.mytime.plan;

import com.mytime.auth.CurrentMember;
import com.mytime.common.TimeRange;
import com.mytime.plan.RecordService.RecordInput;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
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
class RecordController {

    record RecordRequest(
            @NotBlank(message = "무엇을 했는지 입력해 주세요.") @Size(max = 100, message = "이름은 100자까지 쓸 수 있어요.") String title,
            @NotNull(message = "영역을 골라 주세요.") DoRecord.Kind kind,
            Long categoryId,
            @NotNull(message = "날짜를 골라 주세요.") LocalDate date,
            int startMinute,
            int endMinute) {

        RecordInput toInput() {
            return new RecordInput(title, kind, categoryId, date, new TimeRange(startMinute, endMinute));
        }
    }

    record ReflectionRequest(
            @NotNull Reflection.Period period,
            @NotNull(message = "날짜를 골라 주세요.") LocalDate startDate,
            @NotNull @Size(max = 2000, message = "회고는 2,000자까지 쓸 수 있어요.") String content) {
    }

    record Created(Long id) {
    }

    record Filled(int count) {
    }

    private final RecordService records;

    RecordController(RecordService records) {
        this.records = records;
    }

    @PostMapping("/do-records")
    Created add(@CurrentMember Long memberId, @Valid @RequestBody RecordRequest request) {
        return new Created(records.add(memberId, request.toInput()));
    }

    @PutMapping("/do-records/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void change(@CurrentMember Long memberId, @PathVariable Long id, @Valid @RequestBody RecordRequest request) {
        records.change(memberId, id, request.toInput());
    }

    @DeleteMapping("/do-records/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void remove(@CurrentMember Long memberId, @PathVariable Long id) {
        records.remove(memberId, id);
    }

    @PostMapping("/do-records/fill")
    Filled fill(@CurrentMember Long memberId, @RequestParam LocalDate date) {
        return new Filled(records.fill(memberId, date));
    }

    @PutMapping("/reflections")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void reflect(@CurrentMember Long memberId, @Valid @RequestBody ReflectionRequest request) {
        records.reflect(memberId, request.period(), request.startDate(), request.content());
    }
}
