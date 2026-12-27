import { Navigate } from 'react-router';
import { z } from 'zod';
import { Button } from '../../components/Button';
import { ErrorNotice } from '../../components/ErrorNotice';
import { Field } from '../../components/Field';
import { Page } from '../../components/Page';
import { TextLink } from '../../components/TextLink';
import { useApiForm } from '../../components/useApiForm';
import { api } from '../../lib/api';
import { email, required } from '../../lib/fields';
import { AccountGate } from './AccountGate';
import { newPassword, newPasswordHint } from './fields';
import { homeOf, useLogin } from './session';

export function RegisterPage() {
  return (
    <AccountGate>
      {(account) => (account ? <Navigate to={homeOf(account)} replace /> : <RegisterForm />)}
    </AccountGate>
  );
}

const schema = z.object({ fullName: required, email, password: newPassword });

function RegisterForm() {
  const login = useLogin();
  const form = useApiForm({
    schema,
    defaultValues: { fullName: '', email: '', password: '' },
    submit: async (values) => {
      await api('POST', '/auth/register', values);
      await login(values.email, values.password);
    },
  });
  return (
    <Page title="Đăng ký chủ trọ">
      <form onSubmit={form.onSubmit} noValidate className="flex flex-col gap-4">
        <Field label="Họ tên" autoComplete="name" {...form.field('fullName')} />
        <Field label="Email" type="email" autoComplete="username" {...form.field('email')} />
        <Field
          label="Mật khẩu"
          type="password"
          autoComplete="new-password"
          hint={newPasswordHint}
          {...form.field('password')}
        />
        <ErrorNotice error={form.error} />
        <Button type="submit" disabled={form.isPending}>
          Đăng ký
        </Button>
      </form>
      <p>
        Đã có tài khoản? <TextLink to="/login">Đăng nhập</TextLink>
      </p>
      <p>Người thuê không đăng ký ở đây, mà mở liên kết trong email mời của chủ trọ.</p>
    </Page>
  );
}
