import { queryOptions, useQueryClient } from '@tanstack/react-query';
import { api } from './api';

/** One page of a list (SRS 7.1). */
export interface PageOf<Item> {
  items: Item[];
  page: number;
  size: number;
  total: number;
}

export const itemQuery = <Item>(path: string) =>
  queryOptions({ queryKey: [path], queryFn: () => api<Item>('GET', path) });

export const listQuery = <Item>(path: string, page: number, size: number) =>
  queryOptions({
    queryKey: [path, page, size],
    queryFn: () => api<PageOf<Item>>('GET', `${path}?page=${page}&size=${size}`),
  });

/** Loads again what is on the screen under these paths, all pages of a list included. */
export function useReload() {
  const queryClient = useQueryClient();
  return async (...paths: string[]) => {
    await Promise.all(paths.map((path) => queryClient.invalidateQueries({ queryKey: [path] })));
  };
}
