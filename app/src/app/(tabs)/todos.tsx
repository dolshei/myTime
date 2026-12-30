import { EmptyState } from '@/components/empty-state';
import { Screen } from '@/components/screen';

export default function TodosScreen() {
  return (
    <Screen title="할 일">
      <EmptyState title="머릿속 할 일을 모두 꺼내 보세요" description="이번 주에 해야 할 일과 하고 싶은 일을 여기에 모아요." />
    </Screen>
  );
}
