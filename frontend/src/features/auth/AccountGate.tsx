import { useQuery } from '@tanstack/react-query';
import type { ReactNode } from 'react';
import { Button } from '../../components/Button';
import { ErrorNotice } from '../../components/ErrorNotice';
import { Page } from '../../components/Page';
import { accountQuery, type Account } from './session';

/** Waits until it is known who is logged in. */
export function AccountGate({ children }: { children: (account: Account | null) => ReactNode }) {
  const account = useQuery(accountQuery);
  if (account.data !== undefined) return children(account.data);
  if (account.isError && !account.isFetching) {
    return (
      <Page title="Chưa mở được trang">
        <ErrorNotice error={account.error} />
        <Button onClick={() => void account.refetch()}>Thử lại</Button>
      </Page>
    );
  }
  return (
    <p role="status" className="p-4">
      Đang tải…
    </p>
  );
}
