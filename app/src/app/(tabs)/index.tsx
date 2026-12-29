import { EmptyState } from '@/components/empty-state';
import { Screen } from '@/components/screen';
import { formatPlannerDate, plannerDateOf } from '@/lib/planner-day';

export default function TodayScreen() {
  return (
    <Screen eyebrow="오늘" title={formatPlannerDate(plannerDateOf(new Date()))}>
      <EmptyState title="아직 오늘 계획이 없어요" description="이번 주 계획을 세우면 PLAN과 DO를 나란히 볼 수 있어요." />
    </Screen>
  );
}
