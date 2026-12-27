import { useState } from 'react';
import { Navigate, useLocation } from 'react-router';
import { z } from 'zod';
import { Button } from '../../components/Button';
import { ErrorNotice } from '../../components/ErrorNotice';
import { Field } from '../../components/Field';
import { Page } from '../../components/Page';
import { TextLink } from '../../components/TextLink';
import { useApiForm } from '../../components/useApiForm';
import { required } from '../../lib/fields';
import { AccountGate } from './AccountGate';
import { ForgotPasswordForm } from './ForgotPasswordForm';
import { homeOf, useLogin } from './session';

/** What other pages may pass along when they send someone here. */
interface LoginState {
  from?: string;
  notice?: string;
}

export function LoginPage() {
  const state = useLocation().state as LoginState | null;
  const [forgotten, setForgotten] = useState(false);
  return (
    <AccountGate>
      {(account) => {
        if (account) return <Navigate to={state?.from ?? homeOf(account)} replace />;
        if (forgotten) return <ForgotPasswordForm onBack={() => setForgotten(false)} />;
        return <LoginForm notice={state?.notice} onForgotten={() => setForgotten(true)} />;
      }}
    </AccountGate>
  );
}

const schema = z.object({
  email: required,
  password: z.string().min(1, 'Không được để trống'),
});

function LoginForm({ notice, onForgotten }: { notice?: string; onForgotten: () => void }) {
  const login = useLogin();
  const form = useApiForm({
    schema,
    defaultValues: { email: '', password: '' },
    submit: ({ email, password }) => login(email, password),
  });
  return (
    <Page title="Đăng nhập">
      {notice && (
        <p role="status" className="rounded-lg border border-teal-600 bg-teal-50 p-3">
          {notice}
        </p>
      )}
      <form onSubmit={form.onSubmit} noValidate className="flex flex-col gap-4">
        <Field label="Email" type="email" autoComplete="username" {...form.field('email')} />
        <Field
          label="Mật khẩu"
          type="password"
          autoComplete="current-password"
          {...form.field('password')}
        />
        <ErrorNotice error={form.error} />
        <Button type="submit" disabled={form.isPending}>
          Đăng nhập
        </Button>
      </form>
      <Button variant="secondary" onClick={onForgotten}>
        Quên mật khẩu?
      </Button>
      <p>
        Bạn là chủ trọ và chưa có tài khoản? <TextLink to="/register">Đăng ký</TextLink>
      </p>
    </Page>
  );
}
