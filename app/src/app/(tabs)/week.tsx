import { EmptyState } from '@/components/empty-state';
import { Screen } from '@/components/screen';

export default function WeekScreen() {
  return (
    <Screen title="이번 주">
      <EmptyState title="아직 이번 주 계획이 없어요" description="할 일을 꺼내고 고정 시간을 표시하면 빈 시간이 보여요." />
    </Screen>
  );
}
