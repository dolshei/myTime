import { Choices } from '@/components/choice';
import { colors } from '@/constants/theme';
import type { Category } from '@/lib/api';

type Props = { categories: Category[]; value: number | null; onChange: (id: number | null) => void };

export function CategoryChoices({ categories, value, onChange }: Props) {
  return (
    <Choices<number | null>
      options={[
        ...categories.map(({ id, name, color }) => ({ value: id, label: name, color })),
        { value: null, label: '없음', color: colors.uncategorized },
      ]}
      selected={(id) => id === value}
      onPress={onChange}
    />
  );
}

export function categoryColor(categories: Category[], id: number | null): string {
  return categories.find((category) => category.id === id)?.color ?? colors.uncategorized;
}
