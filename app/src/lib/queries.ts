import { useQuery, useQueryClient } from '@tanstack/react-query';

import { api, type Category, type Member } from '@/lib/api';
import type { Week } from '@/lib/plan';

export const useMe = () => useQuery({ queryKey: ['me'], queryFn: () => api<Member>('GET', '/api/me') });

export const useCategories = () =>
  useQuery({ queryKey: ['categories'], queryFn: () => api<Category[]>('GET', '/api/categories') });

export const useWeek = (start: string | undefined) =>
  useQuery({ queryKey: ['week', start], queryFn: () => api<Week>('GET', `/api/weeks/${start}`), enabled: !!start });

/** 주간 계획 화면에 필요한 데이터를 한꺼번에 불러온다. */
export function usePlan(start: string | undefined) {
  const me = useMe();
  const categories = useCategories();
  const week = useWeek(start);
  const queries = [me, categories, week];
  return {
    data:
      me.data && categories.data && week.data
        ? { me: me.data, categories: categories.data, week: week.data }
        : null,
    error: queries.find((query) => query.error && !query.data)?.error ?? null,
    retry: () => queries.forEach((query) => query.error && query.refetch()),
  };
}

/** 계획을 바꾼 뒤 모든 주를 다시 불러온다. 미룬 할 일은 다음 주에도 영향을 준다. */
export function useRefreshPlan() {
  const queryClient = useQueryClient();
  return () => queryClient.invalidateQueries({ queryKey: ['week'] });
}
