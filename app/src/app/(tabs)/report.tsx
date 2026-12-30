import { EmptyState } from '@/components/empty-state';
import { Screen } from '@/components/screen';

export default function ReportScreen() {
  return (
    <Screen title="리포트">
      <EmptyState title="비교할 기록이 아직 없어요" description="실제 시간을 기록하면 계획과 나란히 비교해 드려요." />
    </Screen>
  );
}
