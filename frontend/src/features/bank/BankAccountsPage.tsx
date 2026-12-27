import { useState } from 'react';
import { Actions } from '../../components/Actions';
import { Badge } from '../../components/Badge';
import { Button } from '../../components/Button';
import { ConfirmButton } from '../../components/ConfirmButton';
import { Opener } from '../../components/Opener';
import { Page } from '../../components/Page';
import { PagedList } from '../../components/PagedList';
import { api } from '../../lib/api';
import { formatTime } from '../../lib/format';
import { useReload } from '../../lib/lists';
import { ACCOUNTS, nameOf, type BankAccount } from './accounts';
import { BankAccountForm } from './BankAccountForm';
import { CopyLine } from './CopyLine';
import { SepayGuide } from './SepayGuide';

/** FR-PROP-05 */
export function BankAccountsPage() {
  // Kept in this page only. After leaving it nobody can see the secret again.
  const [withSecret, setWithSecret] = useState<BankAccount | null>(null);
  return (
    <Page title="Tài khoản ngân hàng" wide>
      <p>Hệ thống nhận tiền trọ qua các tài khoản này và tự khớp với hóa đơn nhờ SePay.</p>
      {withSecret && <NewSecret account={withSecret} onDone={() => setWithSecret(null)} />}
      <Opener label="Thêm tài khoản" variant="primary">
        {(close) => <BankAccountForm onSecret={setWithSecret} onDone={close} />}
      </Opener>
      <PagedList<BankAccount>
        path={ACCOUNTS}
        empty="Chưa có tài khoản nào. Thêm tài khoản nhận tiền trọ, rồi làm theo các bước cấu hình SePay ở dưới."
      >
        {(account) => <Entry account={account} onSecret={setWithSecret} />}
      </PagedList>
      <SepayGuide />
    </Page>
  );
}

function NewSecret({ account, onDone }: { account: BankAccount; onDone: () => void }) {
  return (
    <section
      aria-labelledby="new-secret"
      className="flex flex-col gap-3 rounded-lg border-2 border-amber-500 bg-amber-50 p-4"
    >
      <h2 id="new-secret" className="text-lg font-semibold">
        Lưu khóa bí mật ngay bây giờ
      </h2>
      <p>
        Khóa của {nameOf(account)} chỉ hiện một lần. Chép khóa sang SePay trước khi rời trang này.
        Mất khóa thì phải tạo khóa mới.
      </p>
      <CopyLine name="khóa bí mật" value={account.webhookSecret ?? ''} />
      <Button onClick={onDone}>Tôi đã lưu khóa</Button>
    </section>
  );
}

interface EntryProps {
  account: BankAccount;
  onSecret: (account: BankAccount) => void;
}

function Entry({ account, onSecret }: EntryProps) {
  const reload = useReload();
  const { id, accountNumber, active, lastWebhookAt } = account;
  const setActive = async (active: boolean) => {
    await api('PATCH', `${ACCOUNTS}/${id}`, { active });
    await reload(ACCOUNTS);
  };
  const rotate = async () => {
    onSecret(await api<BankAccount>('POST', `${ACCOUNTS}/${id}/rotate-secret`));
  };
  return (
    <>
      <div className="flex justify-between gap-2">
        <h2 className="text-lg font-semibold">{account.bankName}</h2>
        {active ? <Badge color="green">Đang dùng</Badge> : <Badge>Ngừng dùng</Badge>}
      </div>
      <p>
        {accountNumber}, {account.accountHolder}
      </p>
      <p>
        {lastWebhookAt
          ? `Nhận webhook gần nhất lúc ${formatTime(lastWebhookAt)}`
          : 'Chưa nhận webhook nào. Làm theo các bước ở dưới, rồi gửi thử từ SePay.'}
      </p>
      <CopyLine name="địa chỉ webhook" value={account.webhookUrl} />
      <Actions>
        <Opener label="Sửa" name={`Sửa tài khoản ${accountNumber}`}>
          {(close) => <BankAccountForm account={account} onDone={close} />}
        </Opener>
        <ConfirmButton
          label="Tạo lại khóa"
          name={`Tạo lại khóa của ${accountNumber}`}
          confirm="Tạo khóa mới"
          action={rotate}
        >
          Khóa cũ ngừng dùng ngay. Cho tới khi khóa mới được nhập vào SePay, hệ thống từ chối mọi
          thông báo tiền vào của tài khoản này.
        </ConfirmButton>
        {active ? (
          <ConfirmButton
            label="Ngừng dùng"
            name={`Ngừng dùng ${accountNumber}`}
            confirm="Ngừng dùng"
            action={() => setActive(false)}
          >
            Tài khoản {accountNumber} sẽ không còn chọn được cho nhà trọ. Nhà trọ đang dùng tài
            khoản này giữ nguyên cho tới khi bạn đổi.
          </ConfirmButton>
        ) : (
          <ConfirmButton
            label="Dùng lại"
            name={`Dùng lại ${accountNumber}`}
            confirm="Dùng lại"
            action={() => setActive(true)}
          >
            Tài khoản {accountNumber} sẽ lại chọn được cho nhà trọ.
          </ConfirmButton>
        )}
      </Actions>
    </>
  );
}
