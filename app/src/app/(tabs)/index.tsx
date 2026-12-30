import { router } from 'expo-router';
import { SymbolView } from 'expo-symbols';
import { Pressable, StyleSheet } from 'react-native';

import { Button } from '@/components/button';
import { DayTimeline } from '@/components/day-timeline';
import { EmptyState } from '@/components/empty-state';
import { LoadState } from '@/components/load-state';
import { Screen } from '@/components/screen';
import { colors } from '@/constants/theme';
import { planDay } from '@/lib/plan';
import { formatPlannerDate, plannerDateOf } from '@/lib/planner-day';
import { useMe, usePlan } from '@/lib/queries';
import { weekStartOf } from '@/lib/week';

/** 오늘의 PLAN. 실제 시간(DO) 기록은 다음 단계에서 나란히 놓는다. */
export default function TodayScreen() {
  const me = useMe();
  const today = plannerDateOf(new Date());
  const start = me.data && weekStartOf(today, me.data.weekStartDay);
  const { data, error, retry } = usePlan(start);
  if (!data || !start) {
    return <LoadState error={error} retry={retry} />;
  }
  const day = planDay(data.week, data.me, today);
  const planned = day.fixed.length + day.blocks.length > 0;

  return (
    <Screen eyebrow="오늘" title={formatPlannerDate(today)} action={<SettingsButton />}>
      {planned ? (
        <DayTimeline
          day={day}
          todos={data.week.todos}
          categories={data.categories}
          onPressBlock={(block) => router.push({ pathname: '/block', params: { week: start, id: block.id } })}
        />
      ) : (
        <>
          <EmptyState title="아직 오늘 계획이 없어요" description="할 일을 꺼내고 빈 시간에 넣어 이번 주를 계획해 보세요." />
          <Button label="이번 주 계획하기" onPress={() => router.push('/plan/1')} />
        </>
      )}
    </Screen>
  );
}

function SettingsButton() {
  return (
    <Pressable accessibilityRole="button" accessibilityLabel="설정" onPress={() => router.push('/settings')} style={styles.settings}>
      <SymbolView name={{ ios: 'gearshape', android: 'settings', web: 'settings' }} tintColor={colors.ink} size={22} />
    </Pressable>
  );
}

const styles = StyleSheet.create({
  settings: { width: 44, height: 44, alignItems: 'center', justifyContent: 'center' },
});
