import type { RouteObject } from 'react-router';
import { InvitePage } from '../features/auth/InvitePage';
import { LoginPage } from '../features/auth/LoginPage';
import { RegisterPage } from '../features/auth/RegisterPage';
import { ResetPasswordPage } from '../features/auth/ResetPasswordPage';
import { SignedIn } from '../features/auth/SignedIn';
import { BankAccountsPage } from '../features/bank/BankAccountsPage';
import { NotFoundPage } from '../features/home/NotFoundPage';
import { OwnerHomePage } from '../features/home/OwnerHomePage';
import { TenantHomePage } from '../features/home/TenantHomePage';
import { PropertiesPage } from '../features/property/PropertiesPage';
import { PropertyPage } from '../features/property/PropertyPage';
import { TenantPage } from '../features/tenant/TenantPage';
import { TenantsPage } from '../features/tenant/TenantsPage';

/** SRS 9.2 */
export const routes: RouteObject[] = [
  { path: '/login', element: <LoginPage /> },
  { path: '/register', element: <RegisterPage /> },
  { path: '/invite/:token', element: <InvitePage /> },
  { path: '/reset-password/:token', element: <ResetPasswordPage /> },
  {
    element: <SignedIn role="OWNER" />,
    children: [
      { path: '/', element: <OwnerHomePage /> },
      { path: '/properties', element: <PropertiesPage /> },
      { path: '/properties/:id', element: <PropertyPage /> },
      { path: '/bank-accounts', element: <BankAccountsPage /> },
      { path: '/tenants', element: <TenantsPage /> },
      { path: '/tenants/:id', element: <TenantPage /> },
    ],
  },
  { element: <SignedIn role="TENANT" />, children: [{ path: '/my', element: <TenantHomePage /> }] },
  { path: '*', element: <NotFoundPage /> },
];
