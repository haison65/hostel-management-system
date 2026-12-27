import { z } from 'zod';
import { Button } from '../../components/Button';
import { ErrorNotice } from '../../components/ErrorNotice';
import { Field } from '../../components/Field';
import { Page } from '../../components/Page';
import { useApiForm } from '../../components/useApiForm';
import { api } from '../../lib/api';
import { email } from '../../lib/fields';

const schema = z.object({ email });

/** Part of the login page: SRS 9.2 gives it no address of its own. */
export function ForgotPasswordForm({ onBack }: { onBack: () => void }) {
  const form = useApiForm({
    schema,
    defaultValues: { email: '' },
    submit: (values) => api('POST', '/auth/forgot-password', values),
  });
  return (
    <Page title="Quên mật khẩu">
      {form.isSuccess ? (
        <p role="status">
          Nếu email này có tài khoản, bạn sẽ nhận được liên kết đặt lại mật khẩu. Liên kết dùng được
          một lần, trong 30 phút.
        </p>
      ) : (
        <form onSubmit={form.onSubmit} noValidate className="flex flex-col gap-4">
          <Field label="Email" type="email" autoComplete="username" {...form.field('email')} />
          <ErrorNotice error={form.error} />
          <Button type="submit" disabled={form.isPending}>
            Gửi liên kết
          </Button>
        </form>
      )}
      <Button variant="secondary" onClick={onBack}>
        Quay lại đăng nhập
      </Button>
    </Page>
  );
}
