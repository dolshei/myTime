package com.mytime.plan;

import com.mytime.common.ApiException;
import com.mytime.common.TimeRange;
import com.mytime.member.CategoryRepository;
import com.mytime.member.Member;
import com.mytime.member.MemberRepository;
import com.mytime.member.MemberService.WeekStartChanged;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.context.event.EventListener;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 주간 계획. PLAN의 시간이 겹치지 않게 하는 규칙은 모두 여기에서 검사한다. */
@Service
@Transactional
class PlanService {

    record TodoView(Long id, String title, Long categoryId, boolean important, int targetCount,
            Integer estimatedMinutes, long placedCount, long doneCount) {
    }

    record FixedView(Long id, String title, Integer dayOfWeek, LocalDate date, int startMinute, int endMinute,
            LocalDate validFrom, LocalDate validUntil, String externalId) {
    }

    record CalendarEvent(String externalId, String title, LocalDate date, TimeRange time) {
    }

    record BlockView(Long id, Long todoId, String title, LocalDate date, int startMinute, int endMinute,
            PlanStatus status) {
    }

    record CheckView(Long fixedId, LocalDate date, PlanStatus status) {
    }

    record RecordView(Long id, String title, DoRecord.Kind kind, Long categoryId, LocalDate date, int startMinute,
            int endMinute) {
    }

    record ReflectionView(Reflection.Period period, LocalDate startDate, String content) {
    }

    record PeriodView(LocalDate startDate, List<TodoView> todos, List<FixedView> fixed, List<BlockView> blocks,
            List<CheckView> checks, List<RecordView> records, List<ReflectionView> reflections) {
    }

    record TodoInput(String title, Long categoryId, boolean important, int targetCount, Integer estimatedMinutes) {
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

    PlanService(MemberRepository members, CategoryRepository categories, TodoRepository todos,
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

    @Transactional(readOnly = true)
    public PeriodView period(Long memberId, LocalDate startDate, LocalDate last) {
        List<Todo> periodTodos = todos.findByMemberIdAndWeekStartDateBetweenOrderById(memberId, startDate, last);
        Map<Long, List<PlanBlock>> placed = blocks
                .findByMemberIdAndTodoIdIn(memberId, periodTodos.stream().map(Todo::getId).toList()).stream()
                .collect(Collectors.groupingBy(PlanBlock::getTodoId));
        return new PeriodView(startDate,
                periodTodos.stream().map(todo -> view(todo, placed.getOrDefault(todo.getId(), List.of()))).toList(),
                fixedSchedules.findByMemberIdOrderByStartMinuteAscIdAsc(memberId).stream()
                        .filter(fixed -> fixed.isWithin(startDate, last))
                        .map(PlanService::view).toList(),
                blocks.findByMemberIdAndPlannerDateBetweenOrderByPlannerDateAscStartMinuteAsc(memberId, startDate, last)
                        .stream().map(PlanService::view).toList(),
                checks.findByMemberIdAndPlannerDateBetween(memberId, startDate, last).stream()
                        .map(check -> new CheckView(check.getFixedScheduleId(), check.getPlannerDate(), check.getStatus()))
                        .toList(),
                records.findByMemberIdAndPlannerDateBetweenOrderByPlannerDateAscStartMinuteAsc(memberId, startDate, last)
                        .stream().map(PlanService::view).toList(),
                reflections.findByMemberIdAndStartDateBetween(memberId, startDate, last).stream()
                        .map(item -> new ReflectionView(item.getPeriod(), item.getStartDate(), item.getContent()))
                        .toList());
    }

    public Long addTodo(Long memberId, LocalDate date, TodoInput input) {
        Todo todo = new Todo(memberId, lock(memberId).weekStart(date));
        apply(memberId, todo, input);
        return todos.save(todo).getId();
    }

    public void changeTodo(Long memberId, Long id, TodoInput input) {
        lock(memberId);
        Todo todo = findTodo(memberId, id);
        List<PlanBlock> placed = placed(memberId, todo);
        if (input.targetCount() < placed.size()) {
            throw new ApiException(HttpStatus.CONFLICT, "ALREADY_PLACED",
                    "이미 %d번 배치했어요. 횟수를 줄이려면 배치한 시간을 먼저 빼 주세요.".formatted(placed.size()));
        }
        apply(memberId, todo, input);
        placed.forEach(block -> block.rename(todo.getTitle()));
    }

    public void removeTodo(Long memberId, Long id) {
        lock(memberId);
        todos.delete(findTodo(memberId, id));
    }

    /** 아직 배치하지 않은 횟수를 다음 주로 미룬다. */
    public void deferTodo(Long memberId, Long id) {
        lock(memberId);
        Todo todo = findTodo(memberId, id);
        int placed = placed(memberId, todo).size();
        LocalDate nextWeek = todo.getWeekStartDate().plusWeeks(1);
        if (placed == 0) {
            todo.moveTo(nextWeek);
        } else if (placed < todo.getTargetCount()) {
            todos.save(todo.splitRest(placed, nextWeek));
        } else {
            throw new ApiException(HttpStatus.CONFLICT, "ALREADY_PLACED", "이미 모두 배치한 할 일이에요.");
        }
    }

    /**
     * 요일마다 하나씩 만든다. replaceIds는 고치기 전의 일정이다.
     * 반복 일정의 변경은 이번 주부터 적용하고, 지난주까지의 시간표는 그대로 둔다.
     */
    public void saveFixed(Long memberId, List<Long> replaceIds, String title, List<Integer> daysOfWeek, LocalDate date,
            TimeRange time) {
        Member member = lock(memberId);
        LocalDate today = member.today(clock.instant());
        LocalDate thisWeek = member.weekStart(today);
        List<FixedSchedule> replaced = findFixed(memberId, replaceIds);
        List<FixedSchedule> created = date != null
                ? List.of(FixedSchedule.once(memberId, title.strip(), date, time))
                : daysOfWeek.stream().distinct()
                        .map(day -> FixedSchedule.weekly(memberId, title.strip(), day, time, thisWeek)).toList();
        List<FixedSchedule> existing = fixedSchedules.findByMemberIdOrderByStartMinuteAscIdAsc(memberId).stream()
                .filter(fixed -> !fixed.isEnded() && !replaced.contains(fixed))
                .filter(fixed -> fixed.isWeekly() || !fixed.getScheduleDate().isBefore(thisWeek)).toList();
        // 지난 계획은 이미 끝난 일이므로 오늘부터의 계획과만 견준다.
        List<PlanBlock> upcoming = date != null
                ? blocks.findByMemberIdAndPlannerDateBetweenOrderByPlannerDateAscStartMinuteAsc(memberId, date, date)
                : blocks.findByMemberIdAndPlannerDateGreaterThanEqual(memberId, today);
        for (FixedSchedule fixed : created) {
            existing.stream().filter(fixed::conflictsWith).findFirst()
                    .ifPresent(other -> rejectConflict(other.getTitle()));
            upcoming.stream()
                    .filter(block -> fixed.isOn(block.getPlannerDate()) && block.time().overlaps(time)).findFirst()
                    .ifPresent(block -> rejectConflict(block.getTitle()));
        }
        // 가져온 일정을 고쳐도 캘린더와의 연결은 이어받는다.
        String externalId = date == null || replaced.size() != 1 ? null : replaced.getFirst().getExternalEventId();
        if (externalId != null) {
            replaced.getFirst().linkTo(null);
            fixedSchedules.flush();
            created.getFirst().linkTo(externalId);
        }
        fixedSchedules.saveAll(created);
        for (FixedSchedule old : replaced) {
            created.stream().filter(old::isSameDayAs).findFirst().ifPresent(next ->
                    checks.findByFixedScheduleIdAndPlannerDateGreaterThanEqual(old.getId(), thisWeek)
                            .forEach(check -> check.moveTo(next.getId())));
        }
        checks.flush();
        replaced.forEach(old -> retire(old, thisWeek));
    }

    /** 캘린더 일정을 고정 일정으로 더하거나 고친다. 다른 일정과 겹치면 건너뛰고 그 이름을 돌려준다. */
    public List<String> importEvents(Long memberId, List<CalendarEvent> events) {
        lock(memberId);
        List<FixedSchedule> existing = new ArrayList<>(fixedSchedules.findByMemberIdOrderByStartMinuteAscIdAsc(memberId));
        List<String> skipped = new ArrayList<>();
        for (CalendarEvent event : events) {
            String title = event.title().strip();
            FixedSchedule next = FixedSchedule.once(memberId, title, event.date(), event.time());
            Optional<FixedSchedule> saved = fixedSchedules.findByMemberIdAndExternalEventId(memberId, event.externalId());
            boolean conflict = existing.stream()
                    .anyMatch(other -> !saved.filter(other::equals).isPresent() && next.conflictsWith(other))
                    || blocks.findByMemberIdAndPlannerDateBetweenOrderByPlannerDateAscStartMinuteAsc(
                            memberId, event.date(), event.date()).stream()
                    .anyMatch(block -> block.time().overlaps(event.time()));
            if (conflict) {
                skipped.add(title);
            } else if (saved.isPresent()) {
                saved.get().update(title, event.date(), event.time());
            } else {
                next.linkTo(event.externalId());
                existing.add(fixedSchedules.save(next));
            }
        }
        return skipped;
    }

    public void removeFixed(Long memberId, List<Long> ids) {
        Member member = lock(memberId);
        LocalDate thisWeek = member.weekStart(member.today(clock.instant()));
        findFixed(memberId, ids).forEach(fixed -> retire(fixed, thisWeek));
    }

    public void markFixed(Long memberId, Long id, LocalDate date, PlanStatus status) {
        lock(memberId);
        FixedSchedule fixed = fixedSchedules.findByMemberIdAndIdIn(memberId, List.of(id)).stream()
                .filter(found -> found.isOn(date)).findFirst().orElseThrow(ApiException::notFound);
        FixedCheck check = checks.findByFixedScheduleIdAndPlannerDate(id, date)
                .orElseGet(() -> new FixedCheck(memberId, fixed.getId(), date));
        if (status == PlanStatus.NONE) {
            checks.delete(check);
        } else {
            check.mark(status);
            checks.save(check);
        }
    }

    public void markBlock(Long memberId, Long blockId, PlanStatus status) {
        lock(memberId);
        findBlock(memberId, blockId).mark(status);
    }

    private void retire(FixedSchedule fixed, LocalDate thisWeek) {
        if (fixed.startedBefore(thisWeek)) {
            fixed.endBefore(thisWeek);
        } else {
            fixedSchedules.delete(fixed);
        }
    }

    public Long place(Long memberId, Long todoId, LocalDate date, TimeRange time) {
        lock(memberId);
        Todo todo = findTodo(memberId, todoId);
        if (placed(memberId, todo).size() >= todo.getTargetCount()) {
            throw new ApiException(HttpStatus.CONFLICT, "ALREADY_PLACED", "이미 모두 배치한 할 일이에요.");
        }
        checkWeek(todo, date);
        checkFree(memberId, null, date, time);
        return blocks.save(new PlanBlock(memberId, todo, date, time)).getId();
    }

    public void move(Long memberId, Long blockId, LocalDate date, TimeRange time) {
        lock(memberId);
        PlanBlock block = findBlock(memberId, blockId);
        checkWeek(findTodo(memberId, block.getTodoId()), date);
        checkFree(memberId, blockId, date, time);
        block.moveTo(date, time);
    }

    public void unplace(Long memberId, Long blockId) {
        lock(memberId);
        blocks.delete(findBlock(memberId, blockId));
    }

    /** 시작 요일을 바꿔도 이번 주와 앞으로의 할 일이 같은 주에 남게 한다. */
    @EventListener
    void on(WeekStartChanged event) {
        long days = event.newWeek().toEpochDay() - event.oldWeek().toEpochDay();
        todos.findByMemberIdAndWeekStartDateGreaterThanEqual(event.memberId(), event.oldWeek())
                .forEach(todo -> todo.moveTo(todo.getWeekStartDate().plusDays(days)));
    }

    private void apply(Long memberId, Todo todo, TodoInput input) {
        if (input.categoryId() != null && !categories.existsByIdAndMemberId(input.categoryId(), memberId)) {
            throw ApiException.notFound();
        }
        todo.change(input.title().strip(), input.categoryId(), input.important(), input.targetCount(),
                input.estimatedMinutes());
    }

    private void checkWeek(Todo todo, LocalDate date) {
        LocalDate first = todo.getWeekStartDate();
        if (date.isBefore(first) || date.isAfter(first.plusDays(6))) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_INPUT", "할 일이 속한 주에만 배치할 수 있어요.");
        }
    }

    private void checkFree(Long memberId, Long movingId, LocalDate date, TimeRange time) {
        fixedSchedules.findByMemberIdOrderByStartMinuteAscIdAsc(memberId).stream()
                .filter(fixed -> fixed.isOn(date) && fixed.time().overlaps(time)).findFirst()
                .ifPresent(fixed -> rejectConflict(fixed.getTitle()));
        blocks.findByMemberIdAndPlannerDateBetweenOrderByPlannerDateAscStartMinuteAsc(memberId, date, date).stream()
                .filter(block -> !block.getId().equals(movingId) && block.time().overlaps(time)).findFirst()
                .ifPresent(block -> rejectConflict(block.getTitle()));
    }

    private static void rejectConflict(String title) {
        throw new ApiException(HttpStatus.CONFLICT, "TIME_CONFLICT",
                "'%s' 일정과 시간이 겹쳐요.".formatted(title), Map.of("title", title));
    }

    private Member lock(Long memberId) {
        return members.findForUpdate(memberId).orElseThrow(ApiException::notFound);
    }

    private Todo findTodo(Long memberId, Long id) {
        return todos.findByIdAndMemberId(id, memberId).orElseThrow(ApiException::notFound);
    }

    private PlanBlock findBlock(Long memberId, Long id) {
        return blocks.findByIdAndMemberId(id, memberId).orElseThrow(ApiException::notFound);
    }

    private List<FixedSchedule> findFixed(Long memberId, List<Long> ids) {
        List<Long> distinct = ids.stream().distinct().toList();
        List<FixedSchedule> found = fixedSchedules.findByMemberIdAndIdIn(memberId, distinct);
        if (found.size() != distinct.size()) {
            throw ApiException.notFound();
        }
        if (found.stream().anyMatch(FixedSchedule::isEnded)) {
            throw new ApiException(HttpStatus.CONFLICT, "ALREADY_ENDED", "지난 고정 일정은 고칠 수 없어요.");
        }
        return found;
    }

    private List<PlanBlock> placed(Long memberId, Todo todo) {
        return blocks.findByMemberIdAndTodoIdIn(memberId, List.of(todo.getId()));
    }

    private static TodoView view(Todo todo, List<PlanBlock> placed) {
        long done = placed.stream().filter(block -> block.getStatus() == PlanStatus.DONE).count();
        return new TodoView(todo.getId(), todo.getTitle(), todo.getCategoryId(), todo.isImportant(),
                todo.getTargetCount(), todo.getEstimatedMinutes(), placed.size(), done);
    }

    private static FixedView view(FixedSchedule fixed) {
        return new FixedView(fixed.getId(), fixed.getTitle(), fixed.getDayOfWeek(), fixed.getScheduleDate(),
                fixed.time().startMinute(), fixed.time().endMinute(), fixed.getValidFrom(), fixed.getValidUntil(),
                fixed.getExternalEventId());
    }

    private static RecordView view(DoRecord item) {
        return new RecordView(item.getId(), item.getTitle(), item.getKind(), item.getCategoryId(), item.getPlannerDate(),
                item.time().startMinute(), item.time().endMinute());
    }

    private static BlockView view(PlanBlock block) {
        return new BlockView(block.getId(), block.getTodoId(), block.getTitle(), block.getPlannerDate(),
                block.time().startMinute(), block.time().endMinute(), block.getStatus());
    }
}
