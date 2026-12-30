package com.mytime.member;

import com.mytime.auth.CurrentMember;
import com.mytime.common.InvalidTimeRangeException;
import com.mytime.common.PlannerDay;
import com.mytime.common.TimeRange;
import com.mytime.member.MemberService.MemberView;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/me")
class MemberController {

    record SettingsRequest(
            int sleepStartMinute,
            int sleepEndMinute,
            @Min(value = 1, message = "시작 요일을 골라 주세요.") @Max(value = 7, message = "시작 요일을 골라 주세요.") int weekStartDay) {
    }

    private final MemberService members;

    MemberController(MemberService members) {
        this.members = members;
    }

    @GetMapping
    MemberView me(@CurrentMember Long memberId) {
        return members.view(memberId);
    }

    @PutMapping("/settings")
    MemberView changeSettings(@CurrentMember Long memberId, @Valid @RequestBody SettingsRequest request) {
        checkTime(request.sleepStartMinute());
        checkTime(request.sleepEndMinute());
        if (request.sleepStartMinute() == request.sleepEndMinute()) {
            throw new InvalidTimeRangeException("취침 시각과 기상 시각을 다르게 맞춰 주세요.");
        }
        return members.changeSettings(
                memberId, request.sleepStartMinute(), request.sleepEndMinute(), request.weekStartDay());
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void withdraw(@CurrentMember Long memberId) {
        members.withdraw(memberId);
    }

    private static void checkTime(int minute) {
        if (minute < 0 || minute >= PlannerDay.MINUTES || minute % TimeRange.STEP != 0) {
            throw new InvalidTimeRangeException("시간은 10분 단위로 맞춰 주세요.");
        }
    }
}
