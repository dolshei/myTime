import type { TimeRange } from '@/lib/planner-day';
import { dayOfWeek, freeRanges, sleepRanges, totalMinutes, weekDates } from '@/lib/week';

export type Todo = {
  id: number;
  title: string;
  categoryId: number | null;
  important: boolean;
  targetCount: number;
  estimatedMinutes: number | null;
  placedCount: number;
  doneCount: number;
};
export type Fixed = {
  id: number;
  title: string;
  dayOfWeek: number | null;
  date: string | null;
  startMinute: number;
  endMinute: number;
};
export type Block = {
  id: number;
  todoId: number;
  title: string;
  date: string;
  startMinute: number;
  endMinute: number;
  status: 'NONE' | 'DONE' | 'PARTIAL' | 'MISSED';
};
export type Week = { startDate: string; todos: Todo[]; fixed: Fixed[]; blocks: Block[] };
export type Sleep = { sleepStartMinute: number; sleepEndMinute: number };

export type DayPlan = {
  date: string;
  fixed: Fixed[];
  blocks: Block[];
  /** 수면과 고정 일정을 뺀 시간. 할 일을 배치해도 줄지 않는다. */
  available: TimeRange[];
  /** 배치한 할 일까지 뺀, 아직 비어 있는 시간. */
  free: TimeRange[];
};

export const DEFAULT_MINUTES = 60;
export const minutesFor = (todo: Todo) => todo.estimatedMinutes ?? DEFAULT_MINUTES;
export const remaining = (todo: Todo) => todo.targetCount - todo.placedCount;

const range = (item: { startMinute: number; endMinute: number }): TimeRange => ({
  start: item.startMinute,
  end: item.endMinute,
});

export function planDay(week: Week, sleep: Sleep, date: string): DayPlan {
  const fixed = week.fixed.filter((item) => (item.date ? item.date === date : item.dayOfWeek === dayOfWeek(date)));
  const blocks = week.blocks.filter((block) => block.date === date);
  const unavailable = [...sleepRanges(sleep.sleepStartMinute, sleep.sleepEndMinute), ...fixed.map(range)];
  return {
    date,
    fixed,
    blocks,
    available: freeRanges(unavailable),
    free: freeRanges([...unavailable, ...blocks.map(range)]),
  };
}

export const planWeek = (week: Week, sleep: Sleep) => weekDates(week.startDate).map((date) => planDay(week, sleep, date));
export const availableMinutes = (days: DayPlan[]) => days.reduce((sum, day) => sum + totalMinutes(day.available), 0);

/** 중요한 일을 먼저, 그다음은 적은 순서대로. */
export function unplacedTodos(todos: Todo[]): Todo[] {
  return todos.filter((todo) => remaining(todo) > 0).sort((a, b) => Number(b.important) - Number(a.important) || a.id - b.id);
}

export type FixedGroup = { ids: number[]; title: string; days: number[]; date: string | null } & TimeRange;

/** 요일마다 저장된 같은 일정을 '업무 월~금'처럼 한 줄로 묶는다. */
export function groupFixed(fixed: Fixed[]): FixedGroup[] {
  const groups = new Map<string, FixedGroup>();
  for (const item of fixed) {
    const key = [item.title, item.startMinute, item.endMinute, item.date].join('|');
    const group = groups.get(key) ?? { ids: [], title: item.title, days: [], date: item.date, ...range(item) };
    group.ids.push(item.id);
    if (item.dayOfWeek) {
      group.days.push(item.dayOfWeek);
    }
    groups.set(key, group);
  }
  return [...groups.values()];
}

/** 시간표에 그릴 구간. 모두 자는 앞뒤 시간은 접되, 그 시간에 일정이 있으면 펼친다. */
export function visibleRange(days: DayPlan[], sleep: Sleep): TimeRange {
  const awake = freeRanges(sleepRanges(sleep.sleepStartMinute, sleep.sleepEndMinute));
  const items = days.flatMap((day) => [...day.fixed, ...day.blocks].map(range)).concat(awake);
  const start = Math.min(...items.map((item) => item.start));
  const end = Math.max(...items.map((item) => item.end));
  return { start: Math.floor(start / 60) * 60, end: Math.ceil(end / 60) * 60 };
}
