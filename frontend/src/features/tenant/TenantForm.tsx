import { useWatch } from 'react-hook-form';
import { z } from 'zod';
import { Button } from '../../components/Button';
import { ErrorNotice } from '../../components/ErrorNotice';
import { CheckField, Field } from '../../components/Field';
import { Saved } from '../../components/Saved';
import { useApiForm } from '../../components/useApiForm';
import { email, optional, required } from '../../lib/fields';
import type { Tenant } from './tenants';

const schema = z.object({
  fullName: required,
  phone: optional,
  email: z.union([z.literal('').transform(() => null), email]),
  consent: z.boolean(),
  idNumber: optional,
});

type Values = z.output<typeof schema>;

/** Without `idNumber` the stored number stays as it is. */
export type TenantInput = Omit<Values, 'idNumber'> & { idNumber?: string | null };

interface TenantFormProps {
  /** Missing for a new profile. */
  tenant?: Tenant;
  submit: (input: TenantInput) => Promise<unknown>;
}

/** FR-CONT-01 */
export function TenantForm({ tenant, submit }: TenantFormProps) {
  const last4 = tenant?.idNumberLast4;
  const form = useApiForm({
    schema,
    defaultValues: {
      fullName: tenant?.fullName ?? '',
      phone: tenant?.phone ?? '',
      email: tenant?.email ?? '',
      consent: Boolean(tenant?.consentAt),
      idNumber: '',
    },
    submit: ({ idNumber, ...input }) => {
      if (!input.consent) return submit(last4 ? { ...input, idNumber: null } : input);
      return submit(idNumber ? { ...input, idNumber } : input);
    },
    // The full number is not shown again
    afterSave: { idNumber: '' },
  });
  const consent = useWatch({ control: form.form.control, name: 'consent' });
  return (
    <form onSubmit={form.onSubmit} noValidate className="flex flex-col gap-4">
      <Field label="Họ tên" autoComplete="off" {...form.field('fullName')} />
      <Field label="Số điện thoại" type="tel" autoComplete="off" {...form.field('phone')} />
      <Field
        label="Email"
        type="email"
        autoComplete="off"
        hint="Cần có để gửi lời mời, hóa đơn và lời nhắc"
        {...form.field('email')}
      />
      <CheckField
        label="Người thuê đồng ý cho lưu thông tin"
        hint="Thông tin chỉ dùng để lập hợp đồng, gửi hóa đơn và liên hệ trong thời gian thuê. Hãy nói rõ điều này với người thuê trước khi đánh dấu."
        {...form.field('consent')}
      />
      {consent ? (
        <Field
          label="Số giấy tờ tùy thân"
          autoComplete="off"
          hint={
            last4
              ? `Đang lưu số có 4 số cuối là ${last4}. Để trống nếu không đổi.`
              : 'Không bắt buộc. Lưu dạng mã hóa, sau đó chỉ hiện 4 số cuối.'
          }
          {...form.field('idNumber')}
        />
      ) : (
        last4 && (
          <p role="status" className="text-red-800">
            Khi lưu, số giấy tờ đang lưu sẽ bị xóa.
          </p>
        )
      )}
      <ErrorNotice error={form.error} />
      <Button type="submit" disabled={form.isPending}>
        Lưu
      </Button>
      <Saved when={form.isSaved} />
    </form>
  );
}
