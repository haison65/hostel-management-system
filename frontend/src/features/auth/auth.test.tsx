import { screen, waitFor } from '@testing-library/react';
import { expect, test } from 'vitest';
import {
  fill,
  heading,
  noContent,
  openApp,
  OWNER,
  press,
  problem,
  signedIn,
  TENANT,
  token,
  visitor,
} from '../../test/app';

const LOGIN = { Email: 'chutro@example.com', 'Mật khẩu': 'mat-khau-cu' };
const loginAs = (account: object) => ({
  'POST /auth/login': token('access-1'),
  'GET /me': () => Response.json(account),
});

// ---------- login

test('FRAUTH02_a visitor logs in and lands on the page they asked for', async () => {
  const { calls, router } = openApp('/', { ...visitor, ...loginAs(OWNER) });

  await heading('Đăng nhập');
  await fill(LOGIN);
  await press('Đăng nhập');

  expect(await screen.findByText('Chủ Trọ')).toBeTruthy();
  expect(router.state.location.pathname).toBe('/');
  expect(calls).toEqual([
    { method: 'POST', path: '/auth/refresh', body: undefined, token: null },
    {
      method: 'POST',
      path: '/auth/login',
      body: { email: 'chutro@example.com', password: 'mat-khau-cu' },
      token: null,
    },
    { method: 'GET', path: '/me', body: undefined, token: 'access-1' },
  ]);
});

test('FRAUTH02_a reload keeps the session', async () => {
  openApp('/', signedIn(OWNER));

  expect(await screen.findByText('Chủ Trọ')).toBeTruthy();
});

test('FRAUTH02_the button is locked while the server works, and usable after a failure', async () => {
  let answer: (response: Response) => void = () => {};
  const { callsTo } = openApp('/login', {
    ...visitor,
    'POST /auth/login': () => new Promise<Response>((resolve) => (answer = resolve)),
  });
  await fill(LOGIN);
  await press('Đăng nhập');

  const button = screen.getByRole<HTMLButtonElement>('button', { name: 'Đăng nhập' });
  await waitFor(() => expect(callsTo('/auth/login')).toHaveLength(1));
  expect(button.disabled).toBe(true);
  answer(problem(401, 'INVALID_CREDENTIALS', { title: 'Sai email hoặc mật khẩu' }));

  expect((await screen.findByRole('alert')).textContent).toContain('Sai email hoặc mật khẩu');
  expect(button.disabled).toBe(false);
  expect(screen.getByLabelText<HTMLInputElement>('Email').value).toBe('chutro@example.com');
});

test('FRAUTH02_an error shows title, detail and trace id', async () => {
  openApp('/login', {
    ...visitor,
    'POST /auth/login': () =>
      problem(429, 'TOO_MANY_ATTEMPTS', {
        title: 'Sai quá nhiều lần',
        detail: 'Thử lại sau 15 phút',
      }),
  });
  await fill(LOGIN);
  await press('Đăng nhập');

  const alert = (await screen.findByRole('alert')).textContent;
  expect(alert).toContain('Sai quá nhiều lần');
  expect(alert).toContain('Thử lại sau 15 phút');
  expect(alert).toContain('trace-1');
});

test('FRAUTH02_empty fields are reported next to them, without a call', async () => {
  const { callsTo } = openApp('/login', visitor);
  await press('Đăng nhập');

  const email = await screen.findByLabelText('Email');
  await waitFor(() => expect(email.getAttribute('aria-invalid')).toBe('true'));
  const description = email.getAttribute('aria-describedby') ?? '';
  expect(document.getElementById(description)?.textContent).toBe('Không được để trống');
  expect(callsTo('/auth/login')).toHaveLength(0);
});

test('FRAUTH02_an unreachable server is an error to retry, not a logout', async () => {
  let up = false;
  const { router } = openApp('/', {
    ...signedIn(OWNER),
    'POST /auth/refresh': () => (up ? token('access-1')() : new Response('', { status: 502 })),
  });

  expect((await screen.findByRole('alert')).textContent).toContain('Máy chủ đang gặp sự cố');
  expect(router.state.location.pathname).toBe('/');
  up = true;
  await press('Thử lại');

  expect(await screen.findByText('Chủ Trọ')).toBeTruthy();
});

test('FRAUTH02_without a network the notice says so', async () => {
  openApp('/', {
    'POST /auth/refresh': () => Promise.reject(new TypeError('Failed to fetch')),
  });

  expect((await screen.findByRole('alert')).textContent).toContain('Không kết nối được máy chủ');
});

// ---------- leaving

test('FRAUTH02_logout calls the server, forgets the data and shows the login page', async () => {
  const { callsTo, queryClient } = openApp('/', {
    ...signedIn(OWNER),
    'POST /auth/logout': noContent,
  });
  await screen.findByText('Chủ Trọ');
  queryClient.setQueryData(['invoices'], ['secret of this user']);

  await press('Đăng xuất');

  await heading('Đăng nhập');
  expect(callsTo('/auth/logout')).toHaveLength(1);
  expect(queryClient.getQueryData(['invoices'])).toBeUndefined();
});

test('FRAUTH02_a session that ended elsewhere leads to the login page', async () => {
  let ended = false;
  const { queryClient } = openApp('/', {
    ...signedIn(OWNER),
    'POST /auth/refresh': () => (ended ? problem(401, 'UNAUTHENTICATED') : token('access-1')()),
    'POST /auth/logout': () => problem(401, 'UNAUTHENTICATED'),
  });
  await screen.findByText('Chủ Trọ');
  queryClient.setQueryData(['invoices'], ['secret of this user']);
  ended = true;

  await press('Đăng xuất');

  await heading('Đăng nhập');
  expect(queryClient.getQueryData(['invoices'])).toBeUndefined();
});

// ---------- roles

test.each([
  ['an owner', '/my', '/', OWNER],
  ['a tenant', '/', '/my', TENANT],
  ['an owner', '/login', '/', OWNER],
  ['a tenant', '/register', '/my', TENANT],
])('FRAUTH04_%s who opens %s is sent to %s', async (_who, path, home, account) => {
  const { router } = openApp(path, signedIn(account));

  await screen.findByText(account.fullName);
  expect(router.state.location.pathname).toBe(home);
});

test('an unknown address says so', async () => {
  openApp('/nowhere', {});

  await heading('Không tìm thấy trang');
});

// ---------- register

const REGISTER = {
  'Họ tên': 'Chủ Trọ',
  Email: ' chutro@example.com ',
  'Mật khẩu': '10 ký tự !',
};

test('FRAUTH01_registering logs the owner in', async () => {
  const { callsTo } = openApp('/register', {
    ...visitor,
    ...loginAs(OWNER),
    'POST /auth/register': () => Response.json(OWNER, { status: 201 }),
  });
  await fill(REGISTER);
  await press('Đăng ký');

  expect(await screen.findByText('Chủ Trọ')).toBeTruthy();
  expect(callsTo('/auth/register')[0]?.body).toEqual({
    fullName: 'Chủ Trọ',
    email: 'chutro@example.com',
    password: '10 ký tự !',
  });
});

test('FRAUTH01_nine characters are not enough', async () => {
  const { callsTo } = openApp('/register', visitor);
  await fill({ ...REGISTER, Email: 'chutro', 'Mật khẩu': '9 ký tự !' });
  await press('Đăng ký');

  expect(await screen.findByText('Mật khẩu cần ít nhất 10 ký tự')).toBeTruthy();
  expect(screen.getByText('Email không đúng định dạng')).toBeTruthy();
  expect(callsTo('/auth/register')).toHaveLength(0);
});

test('FRAUTH01_field errors of the server appear next to the field', async () => {
  const errors = [{ field: 'password', message: 'Mật khẩu quá dài, tối đa 72 ký tự không dấu' }];
  openApp('/register', {
    ...visitor,
    'POST /auth/register': () => problem(400, 'VALIDATION_ERROR', { errors }),
  });
  await fill(REGISTER);
  await press('Đăng ký');

  const message = await screen.findByText('Mật khẩu quá dài, tối đa 72 ký tự không dấu');
  expect(screen.getByLabelText('Mật khẩu').getAttribute('aria-describedby')).toBe(message.id);
});

test('FRAUTH01_a taken email is explained', async () => {
  openApp('/register', {
    ...visitor,
    'POST /auth/register': () => problem(409, 'EMAIL_TAKEN', { title: 'Email đã có người dùng' }),
  });
  await fill(REGISTER);
  await press('Đăng ký');

  expect((await screen.findByRole('alert')).textContent).toContain('Email đã có người dùng');
});

// ---------- invitations

test('FRAUTH03_an invited person sets a password and sees their page', async () => {
  const { callsTo, router } = openApp('/invite/raw-token', {
    ...visitor,
    ...loginAs(TENANT),
    'POST /auth/accept-invite': () => Response.json(TENANT),
  });
  await heading('Nhận lời mời');
  await fill({ 'Mật khẩu': 'mat-khau-moi' });
  await press('Tạo tài khoản');

  expect(await screen.findByText('Người thuê 01')).toBeTruthy();
  expect(router.state.location.pathname).toBe('/my');
  expect(callsTo('/auth/accept-invite')[0]?.body).toEqual({
    token: 'raw-token',
    password: 'mat-khau-moi',
  });
  expect(callsTo('/auth/login')[0]?.body).toEqual({
    email: 'nguoithue01@example.com',
    password: 'mat-khau-moi',
  });
});

test('FRAUTH03_someone with an account logs in, comes back and adds the profile', async () => {
  const { callsTo, router } = openApp('/invite/raw-token', {
    ...visitor,
    ...loginAs(TENANT),
    'POST /auth/accept-invite': () => Response.json(TENANT),
  });
  (await screen.findByRole('link', { name: 'Đăng nhập để nhận lời mời' })).click();
  await heading('Đăng nhập');
  await fill({ Email: 'nguoithue01@example.com', 'Mật khẩu': 'mat-khau-cu' });
  await press('Đăng nhập');

  await heading('Nhận lời mời');
  expect(screen.getByText(/nguoithue01@example\.com/)).toBeTruthy();
  await press('Thêm vào tài khoản này');

  await waitFor(() => expect(router.state.location.pathname).toBe('/my'));
  expect(callsTo('/auth/accept-invite')).toEqual([
    {
      method: 'POST',
      path: '/auth/accept-invite',
      body: { token: 'raw-token' },
      token: 'access-1',
    },
  ]);
});

test('FRAUTH03_with the wrong account open, logging out leads back to the invitation', async () => {
  openApp('/invite/raw-token', { ...signedIn(OWNER), 'POST /auth/logout': noContent });
  await press('Đăng xuất để dùng email khác');

  expect(await screen.findByLabelText('Mật khẩu')).toBeTruthy();
});

test('AT03_a used or expired invitation is explained', async () => {
  openApp('/invite/raw-token', {
    ...visitor,
    'POST /auth/accept-invite': () =>
      problem(400, 'TOKEN_INVALID', { title: 'Liên kết không dùng được', detail: 'Hãy xin lại' }),
  });
  await fill({ 'Mật khẩu': 'mat-khau-moi' });
  await press('Tạo tài khoản');

  expect((await screen.findByRole('alert')).textContent).toContain('Liên kết không dùng được');
});

// ---------- forgotten password

test('FRAUTH05_asking for a link answers the same for every email', async () => {
  const { callsTo } = openApp('/login', { ...visitor, 'POST /auth/forgot-password': noContent });
  await press('Quên mật khẩu?');
  await heading('Quên mật khẩu');
  await fill({ Email: 'ai-do@example.com' });
  await press('Gửi liên kết');

  expect((await screen.findByRole('status')).textContent).toContain('Nếu email này có tài khoản');
  expect(callsTo('/auth/forgot-password')[0]?.body).toEqual({ email: 'ai-do@example.com' });
  await press('Quay lại đăng nhập');
  await heading('Đăng nhập');
});

test('FRAUTH05_a new password leads to the login page', async () => {
  const { callsTo } = openApp('/reset-password/raw-token', {
    ...visitor,
    'POST /auth/reset-password': noContent,
  });
  await heading('Đặt lại mật khẩu');
  await fill({ 'Mật khẩu mới': 'mat-khau-moi' });
  await press('Đổi mật khẩu');

  await heading('Đăng nhập');
  expect(screen.getByRole('status').textContent).toContain('Đã đổi mật khẩu');
  expect(callsTo('/auth/reset-password')[0]?.body).toEqual({
    token: 'raw-token',
    password: 'mat-khau-moi',
  });
});

test('FRAUTH05_a used or expired link is explained', async () => {
  openApp('/reset-password/raw-token', {
    'POST /auth/reset-password': () =>
      problem(400, 'TOKEN_INVALID', { title: 'Liên kết không dùng được' }),
  });
  await fill({ 'Mật khẩu mới': 'mat-khau-moi' });
  await press('Đổi mật khẩu');

  expect((await screen.findByRole('alert')).textContent).toContain('Liên kết không dùng được');
});
