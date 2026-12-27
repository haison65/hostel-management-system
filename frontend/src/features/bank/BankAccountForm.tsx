import { useQuery } from '@tanstack/react-query';
import { z } from 'zod';
import { Button } from '../../components/Button';
import { ErrorNotice } from '../../components/ErrorNotice';
import { Field, SelectField } from '../../components/Field';
import { Loaded } from '../../components/Loaded';
import { useApiForm } from '../../components/useApiForm';
import { api } from '../../lib/api';
import { required } from '../../lib/fields';
import { useReload } from '../../lib/lists';
import { ACCOUNTS, banksQuery, type BankAccount } from './accounts';

interface BankAccountFormProps {
  /** Missing for a new one. */
  account?: BankAccount;
  /** Gets a new account together with its secret. */
  onSecret?: (account: BankAccount) => void;
  onDone: () => void;
}

const schema = z.object({
  bankBin: z.string().min(1, 'Chọn một ngân hàng'),
  accountNumber: required,
  accountHolder: required,
});

export function BankAccountForm({ account, onSecret, onDone }: BankAccountFormProps) {
  const banks = useQuery(banksQuery);
  const reload = useReload();
  const form = useApiForm({
    schema,
    defaultValues: {
      bankBin: account?.bankBin ?? '',
      accountNumber: account?.accountNumber ?? '',
      accountHolder: account?.accountHolder ?? '',
    },
    submit: async (values) => {
      if (account) {
        await api('PATCH', `${ACCOUNTS}/${account.id}`, values);
      } else {
        onSecret?.(await api<BankAccount>('POST', ACCOUNTS, values));
      }
      await reload(ACCOUNTS);
      onDone();
    },
  });
  return (
    <Loaded query={banks}>
      {({ items }) => (
        <form onSubmit={form.onSubmit} noValidate className="flex flex-col gap-4">
          <SelectField label="Ngân hàng" {...form.field('bankBin')}>
            <option value="">Chọn ngân hàng</option>
            {items.map((bank) => (
              <option key={bank.bin} value={bank.bin}>
                {bank.shortName}, {bank.name}
              </option>
            ))}
          </SelectField>
          <Field label="Số tài khoản" autoComplete="off" {...form.field('accountNumber')} />
          <Field
            label="Tên chủ tài khoản"
            autoComplete="off"
            hint="Viết như trên tài khoản, ví dụ NGUYEN VAN A"
            {...form.field('accountHolder')}
          />
          <ErrorNotice error={form.error} />
          <Button type="submit" disabled={form.isPending}>
            Lưu
          </Button>
        </form>
      )}
    </Loaded>
  );
}
