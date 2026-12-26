import { useMutation } from '@tanstack/react-query';
import { useNavigate, useParams } from 'react-router';
import { z } from 'zod';
import { Button } from '../../components/Button';
import { ErrorNotice } from '../../components/ErrorNotice';
import { Field } from '../../components/Field';
import { Page } from '../../components/Page';
import { TextLink } from '../../components/TextLink';
import { useApiForm } from '../../components/useApiForm';
import { api } from '../../lib/api';
import { AccountGate } from './AccountGate';
import { newPassword, newPasswordHint } from './fields';
import { useLogin, useLogout, type Account } from './session';

/** FR-AUTH-03: a new tenant sets a password, an existing one adds the profile to their account. */
export function InvitePage() {
  const { token = '' } = useParams();
  return (
    <AccountGate>
      {(account) =>
        account ? <LinkAccount token={token} account={account} /> : <CreateAccount token={token} />
      }
    </AccountGate>
  );
}

const schema = z.object({ password: newPassword });

function CreateAccount({ token }: { token: string }) {
  const login = useLogin();
  const navigate = useNavigate();
  const form = useApiForm({
    schema,
    defaultValues: { password: '' },
    submit: async ({ password }) => {
      const account = await api<Account>('POST', '/auth/accept-invite', { token, password });
      await login(account.email, password);
      await navigate('/my', { replace: true });
    },
  });
  return (
    <Page title="Nhận lời mời">
      <p>Đặt mật khẩu để xem hóa đơn phòng trọ của bạn.</p>
      <form onSubmit={form.onSubmit} noValidate className="flex flex-col gap-4">
        <Field
          label="Mật khẩu"
          type="password"
          autoComplete="new-password"
          hint={newPasswordHint}
          {...form.field('password')}
        />
        <ErrorNotice error={form.error} />
        <Button type="submit" disabled={form.isPending}>
          Tạo tài khoản
        </Button>
      </form>
      <p>
        Bạn đã có tài khoản người thuê?{' '}
        <TextLink to="/login" state={{ from: `/invite/${token}` }}>
          Đăng nhập để nhận lời mời
        </TextLink>
      </p>
    </Page>
  );
}

function LinkAccount({ token, account }: { token: string; account: Account }) {
  const navigate = useNavigate();
  const accept = useMutation({
    mutationFn: () => api('POST', '/auth/accept-invite', { token }),
    onSuccess: () => navigate('/my', { replace: true }),
  });
  const logout = useLogout();
  return (
    <Page title="Nhận lời mời">
      <p>
        Bạn đang đăng nhập bằng <strong className="break-all">{account.email}</strong>. Thêm hồ sơ
        thuê phòng trong lời mời vào tài khoản này?
      </p>
      <ErrorNotice error={accept.error ?? logout.error} />
      <Button disabled={accept.isPending} onClick={() => accept.mutate()}>
        Thêm vào tài khoản này
      </Button>
      <Button variant="secondary" disabled={logout.isPending} onClick={() => logout.mutate()}>
        Đăng xuất để dùng email khác
      </Button>
    </Page>
  );
}
