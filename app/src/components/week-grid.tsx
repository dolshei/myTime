import { StyleSheet, Text, View } from 'react-native';

import { categoryColor } from '@/components/category-choices';
import { colors } from '@/constants/theme';
import type { Category } from '@/lib/api';
import { visibleRange, type DayPlan, type Sleep, type Todo } from '@/lib/plan';
import { formatTime, fromOffset } from '@/lib/planner-day';
import { dayName, dayOfMonth, dayOfWeek, formatDuration } from '@/lib/week';

type Props = {
  days: DayPlan[];
  sleep: Sleep;
  todos: Todo[];
  categories: Category[];
  today: string;
  /** free는 가용 시간의 길이를, plan은 배치한 일의 이름을 보여준다. */
  mode: 'free' | 'plan';
};

const HOUR_HEIGHT = { free: 24, plan: 34 };
const LABEL_EVERY = 3 * 60;

export function WeekGrid({ days, sleep, todos, categories, today, mode }: Props) {
  const visible = visibleRange(days, sleep);
  const scale = HOUR_HEIGHT[mode] / 60;
  const place = (start: number, end: number) => ({ top: (start - visible.start) * scale + 1, height: (end - start) * scale - 2 });
  const hours: number[] = [];
  for (let minute = Math.ceil(visible.start / LABEL_EVERY) * LABEL_EVERY; minute <= visible.end; minute += LABEL_EVERY) {
    hours.push(minute);
  }
  const colorOf = (todoId: number) => categoryColor(categories, todos.find((todo) => todo.id === todoId)?.categoryId ?? null);

  return (
    <View>
      <View style={styles.header}>
        {days.map(({ date }) => (
          <Text key={date} style={[styles.day, date === today && styles.today]}>
            {dayName(dayOfWeek(date))}
            {'\n'}
            <Text style={styles.date}>{dayOfMonth(date)}</Text>
          </Text>
        ))}
      </View>
      <View style={[styles.grid, { height: (visible.end - visible.start) * scale }]}>
        <View style={styles.hours}>
          {hours.map((minute) => (
            <Text key={minute} accessibilityLabel={formatTime(minute)} style={[styles.hour, { top: (minute - visible.start) * scale - 7 }]}>
              {fromOffset(minute).hour}
            </Text>
          ))}
        </View>
        {days.map((day) => (
          <View key={day.date} style={styles.column}>
            {(mode === 'free' ? day.available : day.free).map(({ start, end }) => (
              <View key={start} style={[styles.block, mode === 'free' ? styles.free : styles.empty, place(start, end)]}>
                {mode === 'free' && end - start >= 60 ? (
                  <Text numberOfLines={2} style={styles.freeText}>
                    {formatDuration(end - start)}
                  </Text>
                ) : null}
              </View>
            ))}
            {day.fixed.map((item) => (
              <Item key={`f${item.id}`} title={item.title} color={colors.fixed} box={place(item.startMinute, item.endMinute)} />
            ))}
            {mode === 'plan'
              ? day.blocks.map((block) => (
                  <Item
                    key={block.id}
                    title={block.title}
                    color={colorOf(block.todoId)}
                    box={place(block.startMinute, block.endMinute)}
                  />
                ))
              : null}
          </View>
        ))}
      </View>
    </View>
  );
}

function Item({ title, color, box }: { title: string; color: string; box: { top: number; height: number } }) {
  return (
    <View accessible accessibilityLabel={title} style={[styles.block, { backgroundColor: color }, box]}>
      {box.height >= 14 ? (
        <Text numberOfLines={Math.max(1, Math.floor(box.height / 13))} style={styles.itemText}>
          {title}
        </Text>
      ) : null}
    </View>
  );
}

const styles = StyleSheet.create({
  header: { flexDirection: 'row', paddingLeft: 24, marginBottom: 8 },
  day: { flex: 1, textAlign: 'center', fontSize: 13, lineHeight: 18, fontWeight: '500', color: colors.ink },
  today: { fontWeight: '800', backgroundColor: colors.fixed },
  date: { fontSize: 12, fontWeight: '400', color: colors.sub },
  grid: { flexDirection: 'row', gap: 2 },
  hours: { width: 22 },
  hour: { position: 'absolute', right: 4, fontSize: 11, lineHeight: 14, color: colors.sub },
  column: { flex: 1, backgroundColor: colors.ground },
  block: { position: 'absolute', left: 0, right: 0, overflow: 'hidden' },
  free: { backgroundColor: colors.free, alignItems: 'center', justifyContent: 'center' },
  empty: { backgroundColor: '#FFF1EC' },
  freeText: { fontSize: 11, fontWeight: '700', color: colors.freeText, textAlign: 'center' },
  itemText: { fontSize: 10, lineHeight: 12, paddingHorizontal: 2, paddingTop: 1, color: colors.ink },
});
