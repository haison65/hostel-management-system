import { screen, waitFor } from '@testing-library/react';
import { expect, test } from 'vitest';
import {
  fill,
  heading,
  noContent,
  openApp,
  OWNER,
  page,
  press,
  problem,
  signedIn,
  tick,
  type FakeServer,
} from '../../test/app';

const PERSON = {
  id: 't1',
  fullName: 'Người thuê 01',
  phone: '0901234567',
  email: 'nguoithue01@example.com',
  idNumberLast4: null,
  consentAt: null,
  hasAccount: false,
};
const TENANTS = '/tenants?page=0&size=20';
const CONSENT = 'Người thuê đồng ý cho lưu thông tin';

const owner = (person: object = PERSON): FakeServer => ({
  ...signedIn(OWNER),
  [`GET ${TENANTS}`]: () => page([person]),
  'GET /tenants/t1': () => Response.json(person),
});

test('FRCONT01_a name is enough for a new profile', async () => {
  const { callsTo, router } = openApp('/tenants', {
    ...owner(),
    [`GET ${TENANTS}`]: () => page([]),
    'POST /tenants': () => Response.json(PERSON, { status: 201 }),
  });
  expect(await screen.findByText(/Chưa có người thuê nào/)).toBeTruthy();

  await press('Thêm người thuê');
  await fill({ 'Họ tên': 'Người thuê 01' });
  await press('Lưu');

  await heading('Người thuê 01');
  expect(router.state.location.pathname).toBe('/tenants/t1');
  expect(callsTo('/tenants')[0]?.body).toEqual({
    fullName: 'Người thuê 01',
    phone: null,
    email: null,
    consent: false,
  });
});

test('FRCONT01_the id number can be typed only after the consent', async () => {
  const { callsTo } = openApp('/tenants', {
    ...owner(),
    'POST /tenants': () => Response.json(PERSON, { status: 201 }),
  });
  await press('Thêm người thuê');
  await fill({ 'Họ tên': 'Người thuê 01' });
  expect(screen.queryByLabelText('Số giấy tờ tùy thân')).toBeNull();
  // NFR-PRI-01: why it is stored
  expect(screen.getByText(/để lập hợp đồng/)).toBeTruthy();

  await tick(CONSENT);
  await fill({ 'Số giấy tờ tùy thân': '001204012345' });
  await press('Lưu');

  await waitFor(() => expect(callsTo('/tenants')).toHaveLength(1));
  expect(callsTo('/tenants')[0]?.body).toEqual({
    fullName: 'Người thuê 01',
    phone: null,
    email: null,
    consent: true,
    idNumber: '001204012345',
  });
});

test('FRCONT01_a stored id number shows its end and stays when nothing is typed', async () => {
  const { callsTo } = openApp('/tenants/t1', {
    ...owner({ ...PERSON, idNumberLast4: '2345', consentAt: '2027-03-01T08:00:00+07:00' }),
    'PATCH /tenants/t1': () => Response.json(PERSON),
  });
  expect(await screen.findByText(/2345/)).toBeTruthy();

  await fill({ 'Số điện thoại': '' });
  await press('Lưu');

  expect(await screen.findByText('Đã lưu')).toBeTruthy();
  expect(callsTo('/tenants/t1').find((call) => call.method === 'PATCH')?.body).toEqual({
    fullName: 'Người thuê 01',
    phone: null,
    email: 'nguoithue01@example.com',
    consent: true,
  });
});

test('FRCONT01_taking the consent back removes the number and says so', async () => {
  const { callsTo } = openApp('/tenants/t1', {
    ...owner({ ...PERSON, idNumberLast4: '2345', consentAt: '2027-03-01T08:00:00+07:00' }),
    'PATCH /tenants/t1': () => Response.json(PERSON),
  });

  await tick(CONSENT);
  expect(screen.getByText(/số giấy tờ đang lưu sẽ bị xóa/)).toBeTruthy();
  await press('Lưu');

  await screen.findByText('Đã lưu');
  expect(callsTo('/tenants/t1').find((call) => call.method === 'PATCH')?.body).toMatchObject({
    consent: false,
    idNumber: null,
  });
});

test('FRAUTH03_the invitation is sent from the profile', async () => {
  const { callsTo } = openApp('/tenants/t1', {
    ...owner(),
    'POST /tenants/t1/invite': noContent,
  });

  await press('Gửi lời mời');

  expect((await screen.findByText(/72 giờ/)).textContent).toContain('nguoithue01@example.com');
  expect(callsTo('/tenants/t1/invite')).toHaveLength(1);
});

test('FRAUTH03_a refused invitation is explained', async () => {
  openApp('/tenants/t1', {
    ...owner(),
    'POST /tenants/t1/invite': () =>
      problem(409, 'EMAIL_TAKEN', { detail: 'Email này thuộc một tài khoản chủ trọ' }),
  });

  await press('Gửi lời mời');

  expect((await screen.findByRole('alert')).textContent).toContain('tài khoản chủ trọ');
});

test('FRNOTI01_a profile without an email is marked and cannot be invited', async () => {
  openApp('/tenants/t1', owner({ ...PERSON, email: null }));

  expect(await screen.findByText('Chưa có email')).toBeTruthy();
  expect(screen.queryByRole('button', { name: 'Gửi lời mời' })).toBeNull();
});

test('FRAUTH03_a person with an account needs no invitation', async () => {
  openApp('/tenants/t1', owner({ ...PERSON, hasAccount: true }));

  expect(await screen.findByText('Đã có tài khoản')).toBeTruthy();
  expect(screen.queryByRole('button', { name: 'Gửi lời mời' })).toBeNull();
});

test('FRCONT01_the list leads to the profile', async () => {
  openApp('/tenants', owner());

  const link = await screen.findByRole('link', { name: 'Người thuê 01' });

  expect(link.getAttribute('href')).toBe('/tenants/t1');
});
