import { useEffect, useRef, type ComponentRef } from 'react';
import { Pressable, ScrollView, StyleSheet, Text, View } from 'react-native';

import { colors, radius } from '@/constants/theme';

const ROW = 44;
const SETTLE_MS = 120;

type Props = { label: string; items: string[]; index: number; onChange: (index: number) => void };

/** 위아래로 돌리거나 숫자를 눌러 고르는 다이얼. 가운데 줄이 고른 값이다. */
export function Wheel({ label, items, index, onChange }: Props) {
  const scroll = useRef<ComponentRef<typeof ScrollView>>(null);
  const offset = useRef(index * ROW);
  const timer = useRef<ReturnType<typeof setTimeout>>(undefined);
  // 두 다이얼을 연달아 돌려도 멈춘 시점의 최신 값으로 반영한다.
  const latest = useRef({ index, onChange });

  useEffect(() => {
    latest.current = { index, onChange };
  });

  useEffect(() => {
    if (Math.round(offset.current / ROW) !== index) {
      scroll.current?.scrollTo({ y: index * ROW, animated: false });
    }
  }, [index]);

  useEffect(() => () => clearTimeout(timer.current), []);

  function settle() {
    const next = Math.min(items.length - 1, Math.max(0, Math.round(offset.current / ROW)));
    if (Math.abs(offset.current - next * ROW) > 1) {
      scroll.current?.scrollTo({ y: next * ROW, animated: true });
    }
    if (next !== latest.current.index) {
      latest.current.onChange(next);
    }
  }

  function step(by: number) {
    const next = index + by;
    if (next >= 0 && next < items.length) {
      onChange(next);
    }
  }

  return (
    <View
      accessible
      accessibilityRole="adjustable"
      accessibilityLabel={label}
      accessibilityValue={{ text: items[index] }}
      accessibilityActions={[{ name: 'increment' }, { name: 'decrement' }]}
      onAccessibilityAction={({ nativeEvent }) => step(nativeEvent.actionName === 'increment' ? 1 : -1)}
      style={styles.wheel}>
      <View style={styles.selected} />
      <ScrollView
        ref={scroll}
        nestedScrollEnabled
        showsVerticalScrollIndicator={false}
        snapToInterval={ROW}
        decelerationRate="fast"
        scrollEventThrottle={16}
        contentOffset={{ x: 0, y: index * ROW }}
        onLayout={() => scroll.current?.scrollTo({ y: index * ROW, animated: false })}
        onScroll={({ nativeEvent }) => {
          offset.current = nativeEvent.contentOffset.y;
          clearTimeout(timer.current);
          timer.current = setTimeout(settle, SETTLE_MS);
        }}
        contentContainerStyle={styles.content}>
        {items.map((item, i) => (
          <Pressable key={item} onPress={() => onChange(i)} style={styles.row}>
            <Text style={[styles.text, i === index && styles.selectedText]}>{item}</Text>
          </Pressable>
        ))}
      </ScrollView>
    </View>
  );
}

const styles = StyleSheet.create({
  wheel: { flex: 1, height: ROW * 3 },
  selected: { position: 'absolute', left: 0, right: 0, top: ROW, height: ROW, borderRadius: radius.control, backgroundColor: colors.fixed },
  content: { paddingVertical: ROW },
  row: { height: ROW, alignItems: 'center', justifyContent: 'center' },
  text: { fontSize: 19, color: colors.sub },
  selectedText: { fontSize: 22, fontWeight: '700', color: colors.ink },
});
