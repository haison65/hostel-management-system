import { useQueryClient } from '@tanstack/react-query';
import { useNavigate, useParams } from 'react-router';
import { z } from 'zod';
import { Button } from '../../components/Button';
import { ErrorNotice } from '../../components/ErrorNotice';
import { Field } from '../../components/Field';
import { Page } from '../../components/Page';
import { TextLink } from '../../components/TextLink';
import { useApiForm } from '../../components/useApiForm';
import { api } from '../../lib/api';
import { newPassword, newPasswordHint } from './fields';
import { endSession } from './session';

const schema = z.object({ password: newPassword });

export function ResetPasswordPage() {
  const { token } = useParams();
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const form = useApiForm({
    schema,
    defaultValues: { password: '' },
    submit: async ({ password }) => {
      await api('POST', '/auth/reset-password', { token, password });
      // The server has just ended every session of this user, maybe also the one in this tab
      endSession(queryClient);
      await navigate('/login', {
        replace: true,
        state: { notice: 'Đã đổi mật khẩu. Đăng nhập bằng mật khẩu mới.' },
      });
    },
  });
  return (
    <Page title="Đặt lại mật khẩu">
      <form onSubmit={form.onSubmit} noValidate className="flex flex-col gap-4">
        <Field
          label="Mật khẩu mới"
          type="password"
          autoComplete="new-password"
          hint={newPasswordHint}
          {...form.field('password')}
        />
        <ErrorNotice error={form.error} />
        <Button type="submit" disabled={form.isPending}>
          Đổi mật khẩu
        </Button>
      </form>
      <p>
        <TextLink to="/login">Quay lại đăng nhập</TextLink>
      </p>
    </Page>
  );
}
