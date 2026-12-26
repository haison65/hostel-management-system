import type { RouteObject } from 'react-router';
import { InvitePage } from '../features/auth/InvitePage';
import { LoginPage } from '../features/auth/LoginPage';
import { RegisterPage } from '../features/auth/RegisterPage';
import { ResetPasswordPage } from '../features/auth/ResetPasswordPage';
import { SignedIn } from '../features/auth/SignedIn';
import { NotFoundPage } from '../features/home/NotFoundPage';
import { OwnerHomePage } from '../features/home/OwnerHomePage';
import { TenantHomePage } from '../features/home/TenantHomePage';

/** SRS 9.2 */
export const routes: RouteObject[] = [
  { path: '/login', element: <LoginPage /> },
  { path: '/register', element: <RegisterPage /> },
  { path: '/invite/:token', element: <InvitePage /> },
  { path: '/reset-password/:token', element: <ResetPasswordPage /> },
  { element: <SignedIn role="OWNER" />, children: [{ path: '/', element: <OwnerHomePage /> }] },
  { element: <SignedIn role="TENANT" />, children: [{ path: '/my', element: <TenantHomePage /> }] },
  { path: '*', element: <NotFoundPage /> },
];
