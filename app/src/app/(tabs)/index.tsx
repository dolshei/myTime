import { router } from 'expo-router';
import { SymbolView } from 'expo-symbols';
import { Pressable, StyleSheet } from 'react-native';

import { EmptyState } from '@/components/empty-state';
import { Screen } from '@/components/screen';
import { colors } from '@/constants/theme';
import { formatPlannerDate, plannerDateOf } from '@/lib/planner-day';

export default function TodayScreen() {
  return (
    <Screen eyebrow="오늘" title={formatPlannerDate(plannerDateOf(new Date()))} action={<SettingsButton />}>
      <EmptyState title="아직 오늘 계획이 없어요" description="이번 주 계획을 세우면 PLAN과 DO를 나란히 볼 수 있어요." />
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
