package com.mytime.plan;

import com.mytime.common.ApiException;
import com.mytime.common.PlannerDay;
import com.mytime.common.TimeRange;
import com.mytime.member.CategoryRepository;
import com.mytime.member.Member;
import com.mytime.member.MemberRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 실제 시간(DO)과 회고. */
@Service
@Transactional
class RecordService {

    record RecordInput(String title, DoRecord.Kind kind, Long categoryId, LocalDate date, TimeRange time) {
    }

    private final MemberRepository members;
    private final CategoryRepository categories;
    private final TodoRepository todos;
    private final FixedScheduleRepository fixedSchedules;
    private final PlanBlockRepository blocks;
    private final FixedCheckRepository checks;
    private final DoRecordRepository records;
    private final ReflectionRepository reflections;
    private final Clock clock;

    RecordService(MemberRepository members, CategoryRepository categories, TodoRepository todos,
            FixedScheduleRepository fixedSchedules, PlanBlockRepository blocks, FixedCheckRepository checks,
            DoRecordRepository records, ReflectionRepository reflections, Clock clock) {
        this.members = members;
        this.categories = categories;
        this.todos = todos;
        this.fixedSchedules = fixedSchedules;
        this.blocks = blocks;
        this.checks = checks;
        this.records = records;
        this.reflections = reflections;
        this.clock = clock;
    }

    public Long add(Long memberId, RecordInput input) {
        lock(memberId);
        DoRecord created = new DoRecord(memberId, null);
        apply(memberId, created, input);
        return records.save(created).getId();
    }

    public void change(Long memberId, Long id, RecordInput input) {
        lock(memberId);
        apply(memberId, find(memberId, id), input);
    }

    public void remove(Long memberId, Long id) {
        lock(memberId);
        records.delete(find(memberId, id));
    }

    /**
     * 끝난 PLAN을 같은 시간의 DO로 옮기고 완료로 표시한다.
     * 이미 기록한 시간과 겹치거나 일부 완료, 미완료로 표시한 계획은 건너뛴다.
     */
    public int fill(Long memberId, LocalDate date) {
        Member member = lock(memberId);
        List<DoRecord> existing = new ArrayList<>(recordsOn(memberId, date));
        int before = existing.size();
        for (FixedSchedule fixed : fixedSchedules.findByMemberIdOrderByStartMinuteAscIdAsc(memberId)) {
            if (!fixed.isOn(date) || !canFill(member, existing, date, fixed.time())) {
                continue;
            }
            FixedCheck check = checks.findByFixedScheduleIdAndPlannerDate(fixed.getId(), date)
                    .orElseGet(() -> new FixedCheck(memberId, fixed.getId(), date));
            if (check.getStatus() == null || check.getStatus() == PlanStatus.DONE) {
                check.mark(PlanStatus.DONE);
                checks.save(check);
                existing.add(copy(memberId, null, fixed.getTitle(), DoRecord.Kind.FIXED, null, date, fixed.time()));
            }
        }
        for (PlanBlock block : blocks.findByMemberIdAndPlannerDateBetweenOrderByPlannerDateAscStartMinuteAsc(
                memberId, date, date)) {
            boolean open = block.getStatus() == PlanStatus.NONE || block.getStatus() == PlanStatus.DONE;
            if (open && canFill(member, existing, date, block.time())) {
                block.mark(PlanStatus.DONE);
                Long categoryId = todos.findByIdAndMemberId(block.getTodoId(), memberId).map(Todo::getCategoryId).orElse(null);
                existing.add(copy(memberId, block.getId(), block.getTitle(), DoRecord.Kind.TODO, categoryId, date, block.time()));
            }
        }
        return existing.size() - before;
    }

    /** 내용을 비우면 회고를 지운다. */
    public void reflect(Long memberId, Reflection.Period period, LocalDate startDate, String content) {
        lock(memberId);
        Reflection reflection = reflections.findByMemberIdAndPeriodAndStartDate(memberId, period, startDate)
                .orElseGet(() -> new Reflection(memberId, period, startDate));
        if (content.isBlank()) {
            reflections.delete(reflection);
        } else {
            reflection.write(content.strip());
            reflections.save(reflection);
        }
    }

    private boolean canFill(Member member, List<DoRecord> existing, LocalDate date, TimeRange time) {
        boolean ended = !PlannerDay.toDateTime(date, time.endMinute()).isAfter(member.now(clock.instant()));
        return ended && existing.stream().noneMatch(item -> item.time().overlaps(time));
    }

    private DoRecord copy(Long memberId, Long blockId, String title, DoRecord.Kind kind, Long categoryId, LocalDate date,
            TimeRange time) {
        DoRecord created = new DoRecord(memberId, blockId);
        created.change(title, kind, categoryId, date, time);
        return records.save(created);
    }

    private void apply(Long memberId, DoRecord target, RecordInput input) {
        if (input.kind() == DoRecord.Kind.TODO && input.categoryId() != null
                && !categories.existsByIdAndMemberId(input.categoryId(), memberId)) {
            throw ApiException.notFound();
        }
        recordsOn(memberId, input.date()).stream()
                .filter(item -> !item.getId().equals(target.getId()) && item.time().overlaps(input.time())).findFirst()
                .ifPresent(item -> {
                    throw new ApiException(HttpStatus.CONFLICT, "TIME_CONFLICT",
                            "'%s' 기록과 시간이 겹쳐요.".formatted(item.getTitle()));
                });
        target.change(input.title().strip(), input.kind(), input.categoryId(), input.date(), input.time());
    }

    private List<DoRecord> recordsOn(Long memberId, LocalDate date) {
        return records.findByMemberIdAndPlannerDateBetweenOrderByPlannerDateAscStartMinuteAsc(memberId, date, date);
    }

    private Member lock(Long memberId) {
        return members.findForUpdate(memberId).orElseThrow(ApiException::notFound);
    }

    private DoRecord find(Long memberId, Long id) {
        return records.findByIdAndMemberId(id, memberId).orElseThrow(ApiException::notFound);
    }
}
