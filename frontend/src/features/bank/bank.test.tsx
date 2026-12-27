import { screen, waitFor } from '@testing-library/react';
import { expect, test, vi } from 'vitest';
import {
  fill,
  openApp,
  OWNER,
  page,
  press,
  problem,
  signedIn,
  type FakeServer,
} from '../../test/app';

const ACCOUNT = {
  id: 'b1',
  bankBin: '970436',
  bankName: 'Vietcombank',
  accountNumber: '0123456789',
  accountHolder: 'CHU TRO MAU',
  active: true,
  lastWebhookAt: null,
  webhookUrl: 'https://qlpt.example.com/api/v1/webhooks/sepay/b1',
};
const ACCOUNTS = '/bank-accounts?page=0&size=20';

const owner: FakeServer = {
  ...signedIn(OWNER),
  [`GET ${ACCOUNTS}`]: () => page([ACCOUNT]),
  'GET /banks?page=0&size=100': () =>
    page([
      { bin: '970422', shortName: 'MB Bank', name: 'Ngân hàng TMCP Quân đội' },
      { bin: '970436', shortName: 'Vietcombank', name: 'Ngân hàng TMCP Ngoại Thương Việt Nam' },
    ]),
};

test('FRPROP05_a new account shows its secret once, ready to copy', async () => {
  const writeText = vi.fn(() => Promise.resolve());
  vi.stubGlobal('navigator', { clipboard: { writeText } });
  const { callsTo } = openApp('/bank-accounts', {
    ...owner,
    [`GET ${ACCOUNTS}`]: () => page([]),
    'POST /bank-accounts': () =>
      Response.json({ ...ACCOUNT, webhookSecret: 'khoa-chi-hien-mot-lan' }, { status: 201 }),
  });
  expect(await screen.findByText(/Chưa có tài khoản nào/)).toBeTruthy();

  await press('Thêm tài khoản');
  await fill({
    'Ngân hàng': '970436',
    'Số tài khoản': '0123456789',
    'Tên chủ tài khoản': 'CHU TRO MAU',
  });
  await press('Lưu');

  expect(await screen.findByText('khoa-chi-hien-mot-lan')).toBeTruthy();
  expect(callsTo('/bank-accounts')[0]?.body).toEqual({
    bankBin: '970436',
    accountNumber: '0123456789',
    accountHolder: 'CHU TRO MAU',
  });
  await press('Sao chép khóa bí mật');
  expect(writeText).toHaveBeenCalledWith('khoa-chi-hien-mot-lan');
  expect(await screen.findByText('Đã sao chép')).toBeTruthy();

  await press('Tôi đã lưu khóa');
  expect(screen.queryByText('khoa-chi-hien-mot-lan')).toBeNull();
});

test('FRPROP05_without a clipboard the page says to copy by hand', async () => {
  vi.stubGlobal('navigator', {});
  openApp('/bank-accounts', owner);

  await press('Sao chép địa chỉ webhook');

  expect(await screen.findByText(/hãy chọn và chép tay/)).toBeTruthy();
});

test('FRPROP05_the page tells whether webhooks arrive', async () => {
  openApp('/bank-accounts', {
    ...owner,
    [`GET ${ACCOUNTS}`]: () =>
      page([ACCOUNT, { ...ACCOUNT, id: 'b2', lastWebhookAt: '2027-04-03T09:00:05+07:00' }]),
  });

  expect(await screen.findByText(/Chưa nhận webhook nào/)).toBeTruthy();
  expect(screen.getByText(/09:00 03\/04\/2027/)).toBeTruthy();
});

test('FRPROP05_the steps of SRS 8.3 are on the page', async () => {
  openApp('/bank-accounts', owner);

  const guide = (await screen.findByText('Cách cấu hình SePay')).closest('details');

  const steps = [...(guide?.querySelectorAll('li') ?? [])].map((step) => step.textContent);
  expect(steps).toHaveLength(5);
  expect(steps[1]).toContain('PT');
  expect(steps[2]).toContain('HMAC-SHA256');
});

test('FRPROP05_a new secret is made only after a warning', async () => {
  const { callsTo } = openApp('/bank-accounts', {
    ...owner,
    'POST /bank-accounts/b1/rotate-secret': () =>
      Response.json({ ...ACCOUNT, webhookSecret: 'khoa-moi' }),
  });

  await press('Tạo lại khóa của 0123456789');
  expect(screen.getByText(/Khóa cũ ngừng dùng ngay/)).toBeTruthy();
  expect(callsTo('/bank-accounts/b1/rotate-secret')).toHaveLength(0);
  await press('Tạo khóa mới');

  expect(await screen.findByText('khoa-moi')).toBeTruthy();
});

test('FRPROP05_an account is corrected, and a duplicate is explained', async () => {
  const { callsTo } = openApp('/bank-accounts', {
    ...owner,
    'PATCH /bank-accounts/b1': () =>
      problem(400, 'VALIDATION_ERROR', {
        errors: [{ field: 'accountNumber', message: 'Bạn đã thêm tài khoản này rồi' }],
      }),
  });

  await press('Sửa tài khoản 0123456789');
  await fill({ 'Ngân hàng': '970422', 'Số tài khoản': '999' });
  await press('Lưu');

  expect(await screen.findByText('Bạn đã thêm tài khoản này rồi')).toBeTruthy();
  expect(callsTo('/bank-accounts/b1')[0]?.body).toEqual({
    bankBin: '970422',
    accountNumber: '999',
    accountHolder: 'CHU TRO MAU',
  });
});

test('FRPROP05_an account is taken out of use after a question', async () => {
  const { callsTo } = openApp('/bank-accounts', {
    ...owner,
    'PATCH /bank-accounts/b1': () => Response.json({ ...ACCOUNT, active: false }),
  });

  await press('Ngừng dùng 0123456789');
  await press('Ngừng dùng');

  await waitFor(() => expect(callsTo('/bank-accounts/b1')).toHaveLength(1));
  expect(callsTo('/bank-accounts/b1')[0]?.body).toEqual({ active: false });
});
