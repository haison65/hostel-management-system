import { MutationCache, QueryCache, QueryClient } from '@tanstack/react-query';
import { endSession } from '../features/auth/session';
import { isUnauthenticated } from '../lib/api';

export function createQueryClient(): QueryClient {
  // Wherever the end of the session is noticed, the app goes to the login page
  const onError = (error: Error) => {
    if (isUnauthenticated(error)) endSession(queryClient);
  };
  const queryClient = new QueryClient({
    queryCache: new QueryCache({ onError }),
    mutationCache: new MutationCache({ onError }),
    // Every screen shows its error with a button to try again
    defaultOptions: { queries: { retry: false } },
  });
  return queryClient;
}
