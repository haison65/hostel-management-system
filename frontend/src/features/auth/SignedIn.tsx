import { Navigate, Outlet, useLocation } from 'react-router';
import { Button } from '../../components/Button';
import { ErrorNotice } from '../../components/ErrorNotice';
import { AccountGate } from './AccountGate';
import { homeOf, useLogout, type Account } from './session';

/** The frame around all pages of one role (SRS 9.2). The server checks the role again. */
export function SignedIn({ role }: { role: Account['role'] }) {
  const { pathname } = useLocation();
  return (
    <AccountGate>
      {(account) => {
        if (!account) return <Navigate to="/login" state={{ from: pathname }} replace />;
        if (account.role !== role) return <Navigate to={homeOf(account)} replace />;
        return (
          <>
            <Header account={account} />
            <Outlet />
          </>
        );
      }}
    </AccountGate>
  );
}

function Header({ account }: { account: Account }) {
  const logout = useLogout();
  return (
    <header className="border-b border-slate-300 bg-white">
      <div className="mx-auto flex max-w-5xl items-center justify-between gap-4 px-4 py-2">
        <p className="min-w-0 truncate font-medium">{account.fullName}</p>
        <div className="shrink-0">
          <Button variant="secondary" disabled={logout.isPending} onClick={() => logout.mutate()}>
            Đăng xuất
          </Button>
        </div>
      </div>
      <ErrorNotice error={logout.error} />
    </header>
  );
}
