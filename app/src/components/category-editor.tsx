import { useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';
import { Pressable, StyleSheet, View } from 'react-native';

import { Button } from '@/components/button';
import { Choices } from '@/components/choice';
import { ErrorText } from '@/components/error-text';
import { TextField } from '@/components/text-field';
import { categoryPalette, colors, radius, spacing } from '@/constants/theme';
import { api, type Category } from '@/lib/api';
import { useRefreshPlan } from '@/lib/queries';
import { useSubmit } from '@/lib/use-submit';

type Draft = { id: number | null; name: string; color: string };

/** 영역을 누르면 이름과 색을 고친다. */
export function CategoryEditor({ categories }: { categories: Category[] }) {
  const queryClient = useQueryClient();
  const refreshPlan = useRefreshPlan();
  const { busy, error, submit } = useSubmit();
  const [draft, setDraft] = useState<Draft | null>(null);

  function finish(action: () => Promise<unknown>) {
    return submit(async () => {
      await action();
      await queryClient.invalidateQueries({ queryKey: ['categories'] });
      await refreshPlan();
      setDraft(null);
    });
  }

  function startNew() {
    const unused = categoryPalette.find((color) => !categories.some((category) => category.color === color));
    setDraft({ id: null, name: '', color: unused ?? categoryPalette[0] });
  }

  return (
    <View style={styles.editor}>
      <Choices
        options={[
          ...categories.map(({ id, name, color }) => ({ value: id, label: name, color })),
          { value: 0, label: '+ 추가' },
        ]}
        selected={(id) => draft !== null && (draft.id ?? 0) === id}
        onPress={(id) => {
          const category = categories.find((item) => item.id === id);
          if (category) {
            setDraft({ ...category });
          } else {
            startNew();
          }
        }}
      />
      {draft ? (
        <View style={styles.form}>
          <TextField
            label="영역 이름"
            value={draft.name}
            onChangeText={(name) => setDraft({ ...draft, name })}
            maxLength={20}
            placeholder="예: 가족"
          />
          <View style={styles.colors}>
            {categoryPalette.map((color, i) => (
              <Pressable
                key={color}
                accessibilityRole="button"
                accessibilityLabel={`색 ${i + 1}`}
                accessibilityState={{ selected: draft.color === color }}
                onPress={() => setDraft({ ...draft, color })}
                style={[styles.color, { backgroundColor: color }, draft.color === color && styles.selected]}
              />
            ))}
          </View>
          <ErrorText message={error} />
          <Button
            label={draft.id ? '영역 저장' : '영역 추가'}
            busy={busy}
            disabled={!draft.name.trim()}
            onPress={() => {
              const body = { name: draft.name, color: draft.color };
              finish(() =>
                draft.id ? api('PUT', `/api/categories/${draft.id}`, body) : api('POST', '/api/categories', body),
              );
            }}
          />
          {draft.id ? (
            <Button
              kind="plain"
              label="영역 삭제(할 일은 남아요)"
              disabled={busy}
              onPress={() => finish(() => api('DELETE', `/api/categories/${draft.id}`))}
            />
          ) : null}
        </View>
      ) : null}
    </View>
  );
}

const styles = StyleSheet.create({
  editor: { gap: spacing.md },
  form: { gap: spacing.md, backgroundColor: colors.ground, borderRadius: radius.button, padding: spacing.md },
  colors: { flexDirection: 'row', justifyContent: 'space-between' },
  color: { width: 36, height: 36, borderRadius: 18 },
  selected: { borderWidth: 3, borderColor: colors.ink },
});
