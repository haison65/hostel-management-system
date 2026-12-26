import { queryOptions, useMutation, useQueryClient, type QueryClient } from '@tanstack/react-query';
import { api, isUnauthenticated, refresh, setAccessToken } from '../../lib/api';

export interface Account {
  id: string;
  email: string;
  fullName: string;
  role: 'OWNER' | 'TENANT';
}

export const homeOf = (account: Account) => (account.role === 'OWNER' ? '/' : '/my');

/** The logged-in account, or null. */
export const accountQuery = queryOptions({
  queryKey: ['account'],
  staleTime: Infinity,
  queryFn: async (): Promise<Account | null> => {
    try {
      await refresh();
      return await api<Account>('GET', '/me');
    } catch (error) {
      if (isUnauthenticated(error)) return null;
      throw error;
    }
  },
});

/** Forgets the user and everything that was loaded for them. */
export function endSession(queryClient: QueryClient) {
  setAccessToken(null);
  queryClient.setQueryData(accountQuery.queryKey, null);
  queryClient.removeQueries({ predicate: (query) => query.queryKey[0] !== 'account' });
}

export function useLogin() {
  const queryClient = useQueryClient();
  return async (email: string, password: string) => {
    const session = await api<{ accessToken: string }>('POST', '/auth/login', { email, password });
    setAccessToken(session.accessToken);
    queryClient.setQueryData(accountQuery.queryKey, await api<Account>('GET', '/me'));
  };
}

export function useLogout() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: () => api('POST', '/auth/logout'),
    onSuccess: () => endSession(queryClient),
  });
}
