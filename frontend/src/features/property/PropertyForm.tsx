import { useQuery } from '@tanstack/react-query';
import { z } from 'zod';
import { Button } from '../../components/Button';
import { ErrorNotice } from '../../components/ErrorNotice';
import { Field, SelectField } from '../../components/Field';
import { Loaded } from '../../components/Loaded';
import { Saved } from '../../components/Saved';
import { useApiForm } from '../../components/useApiForm';
import { asText, optional, required, wholeNumber } from '../../lib/fields';
import { accountChoices, nameOf } from '../bank/accounts';
import type { Property } from './properties';

const schema = z.object({
  name: required,
  address: required,
  billingDay: wholeNumber(1, 28),
  dueDays: wholeNumber(1, 30),
  holdHours: wholeNumber(1, 720),
  bankAccountId: optional,
});

export type PropertyInput = z.output<typeof schema>;

interface PropertyFormProps {
  /** Missing for a new one. */
  property?: Property;
  submit: (input: PropertyInput) => Promise<unknown>;
}

/** FR-PROP-01 */
export function PropertyForm({ property, submit }: PropertyFormProps) {
  const accounts = useQuery(accountChoices);
  const current = property?.bankAccountId ?? null;
  const form = useApiForm({
    schema,
    defaultValues: {
      name: property?.name ?? '',
      address: property?.address ?? '',
      billingDay: asText(property?.billingDay ?? 1),
      dueDays: asText(property?.dueDays ?? 5),
      holdHours: asText(property?.holdHours ?? 48),
      bankAccountId: current ?? '',
    },
    submit,
  });
  return (
    <Loaded query={accounts}>
      {({ items }) => (
        <form onSubmit={form.onSubmit} noValidate className="flex flex-col gap-4">
          <Field label="Tên nhà trọ" autoComplete="off" {...form.field('name')} />
          <Field label="Địa chỉ" autoComplete="off" {...form.field('address')} />
          <Field
            label="Ngày chốt"
            inputMode="numeric"
            hint="Ngày ghi chỉ số và lập hóa đơn mỗi tháng, từ 1 đến 28"
            {...form.field('billingDay')}
          />
          <Field
            label="Số ngày tới hạn"
            inputMode="numeric"
            hint="Người thuê có bao nhiêu ngày để trả, từ 1 đến 30"
            {...form.field('dueDays')}
          />
          <Field
            label="Số giờ giữ phòng"
            inputMode="numeric"
            hint="Thời gian chờ khách chuyển cọc, từ 1 đến 720 giờ"
            {...form.field('holdHours')}
          />
          <SelectField
            label="Tài khoản nhận tiền"
            hint={
              items.length === 0
                ? 'Chưa có tài khoản nào. Bạn thêm sau ở trang Ngân hàng cũng được.'
                : 'Hóa đơn của nhà trọ này nhận tiền vào đây'
            }
            {...form.field('bankAccountId')}
          >
            <option value="">Chưa chọn</option>
            {items
              .filter(({ id, active }) => active || id === current)
              .map((account) => (
                <option key={account.id} value={account.id}>
                  {nameOf(account)}
                </option>
              ))}
          </SelectField>
          <ErrorNotice error={form.error} />
          <Button type="submit" disabled={form.isPending}>
            Lưu
          </Button>
          <Saved when={form.isSaved} />
        </form>
      )}
    </Loaded>
  );
}
