import { screen, waitFor, within } from '@testing-library/react';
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
  TENANT,
  type FakeServer,
} from '../../test/app';

const HOA_MAI = {
  id: 'p1',
  name: 'Hoa Mai',
  address: '1 Đường Thử',
  billingDay: 1,
  dueDays: 5,
  holdHours: 48,
  bankAccountId: null,
  archivedAt: null,
};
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
const P101 = {
  id: 'r1',
  code: 'P101',
  floor: 1,
  baseRent: 2500000,
  maxOccupants: 4,
  maintenance: false,
  note: 'Gần cầu thang',
  status: 'VACANT',
};
const FLAT = {
  id: 'g1',
  effectiveFrom: '2027-01-01',
  model: 'FLAT',
  unitPrice: 2400,
  tiers: null,
  warning: null,
};
const ELECTRICITY = {
  id: 's1',
  name: 'Điện',
  kind: 'METERED',
  utility: 'ELECTRICITY',
  unit: 'kWh',
  active: true,
  currentPrice: FLAT,
};
const PROPERTIES = '/properties?page=0&size=20';
const ROOMS = '/properties/p1/rooms?page=0&size=100';
const SERVICES = '/properties/p1/services?page=0&size=100';
const PRICES = '/services/s1/prices?page=0&size=20';
const ACCOUNTS = 'GET /bank-accounts?page=0&size=100';

const owner: FakeServer = {
  ...signedIn(OWNER),
  'GET /properties/p1': () => Response.json(HOA_MAI),
  [ACCOUNTS]: () => page([ACCOUNT]),
  [`GET ${ROOMS}`]: () => page([P101]),
  [`GET ${SERVICES}`]: () => page([ELECTRICITY]),
  [`GET ${PRICES}`]: () => page([FLAT]),
};

// ---------- properties

test('FRPROP01_an empty list says what to do, and a new property opens at once', async () => {
  const { callsTo, router } = openApp('/properties', {
    ...owner,
    [`GET ${PROPERTIES}`]: () => page([]),
    'POST /properties': () => Response.json(HOA_MAI, { status: 201 }),
  });
  expect(await screen.findByText(/Chưa có nhà trọ nào/)).toBeTruthy();

  await press('Thêm nhà trọ');
  await fill({
    'Tên nhà trọ': 'Hoa Mai',
    'Địa chỉ': '1 Đường Thử',
    'Tài khoản nhận tiền': 'b1',
  });
  await press('Lưu');

  await heading('Hoa Mai');
  expect(router.state.location.pathname).toBe('/properties/p1');
  expect(callsTo('/properties')[0]?.body).toEqual({
    name: 'Hoa Mai',
    address: '1 Đường Thử',
    billingDay: 1,
    dueDays: 5,
    holdHours: 48,
    bankAccountId: 'b1',
  });
});

test('FRPROP01_numbers outside their range are reported without a call', async () => {
  const { callsTo } = openApp('/properties', { ...owner, [`GET ${PROPERTIES}`]: () => page([]) });
  await press('Thêm nhà trọ');
  await fill({ 'Tên nhà trọ': 'Hoa Mai', 'Địa chỉ': '1 Đường Thử', 'Ngày chốt': '29' });
  await press('Lưu');

  expect(await screen.findByText('Nhập số từ 1 đến 28')).toBeTruthy();
  expect(callsTo('/properties')).toHaveLength(0);
});

test('FRPROP01_the list marks archived properties', async () => {
  openApp('/properties', {
    ...owner,
    [`GET ${PROPERTIES}`]: () =>
      page([
        HOA_MAI,
        { ...HOA_MAI, id: 'p2', name: 'Cũ', archivedAt: '2027-03-01T08:00:00+07:00' },
      ]),
  });

  const items = await screen.findAllByRole('listitem');
  expect(items[0]?.textContent).not.toContain('Đã lưu trữ');
  expect(items[1]?.textContent).toContain('Đã lưu trữ');
});

test('SRS71_a long list is read page by page', async () => {
  openApp('/properties', {
    ...owner,
    [`GET ${PROPERTIES}`]: () => page([HOA_MAI], { total: 21 }),
    'GET /properties?page=1&size=20': () =>
      page([{ ...HOA_MAI, id: 'p2', name: 'Bình An' }], { page: 1, total: 21 }),
  });
  await screen.findByText('Hoa Mai');

  await press('Trang sau');

  expect(await screen.findByText('Bình An')).toBeTruthy();
  expect(screen.queryByText('Hoa Mai')).toBeNull();
  expect(screen.getByText('Trang 2 trên 2')).toBeTruthy();
  expect(screen.getByRole<HTMLButtonElement>('button', { name: 'Trang sau' }).disabled).toBe(true);
});

test('SRS91_a list that cannot be loaded offers another try', async () => {
  let up = false;
  openApp('/properties', {
    ...owner,
    [`GET ${PROPERTIES}`]: () =>
      up ? page([HOA_MAI]) : problem(500, 'INTERNAL_SERVER_ERROR', { title: 'Hệ thống gặp lỗi' }),
  });
  expect((await screen.findByRole('alert')).textContent).toContain('Hệ thống gặp lỗi');
  up = true;

  await press('Thử lại');

  expect(await screen.findByText('Hoa Mai')).toBeTruthy();
});

test('FRPROP01_the settings change the property and can take the account away', async () => {
  const { callsTo } = openApp('/properties/p1?tab=settings', {
    ...owner,
    'GET /properties/p1': () => Response.json({ ...HOA_MAI, bankAccountId: 'b1' }),
    'PATCH /properties/p1': () => Response.json(HOA_MAI),
  });
  const account = await screen.findByLabelText<HTMLSelectElement>('Tài khoản nhận tiền');
  expect(account.value).toBe('b1');

  await fill({ 'Ngày chốt': '25', 'Tài khoản nhận tiền': '' });
  await press('Lưu');

  expect(await screen.findByText('Đã lưu')).toBeTruthy();
  expect(callsTo('/properties/p1').find((call) => call.method === 'PATCH')?.body).toEqual({
    name: 'Hoa Mai',
    address: '1 Đường Thử',
    billingDay: 25,
    dueDays: 5,
    holdHours: 48,
    bankAccountId: null,
  });
});

test('FRPROP01_only accounts in use are offered, but the current one is kept', async () => {
  openApp('/properties/p1?tab=settings', {
    ...owner,
    'GET /properties/p1': () => Response.json({ ...HOA_MAI, bankAccountId: 'b2' }),
    [ACCOUNTS]: () =>
      page([
        ACCOUNT,
        { ...ACCOUNT, id: 'b2', active: false },
        { ...ACCOUNT, id: 'b3', active: false },
      ]),
  });

  const account = await screen.findByLabelText<HTMLSelectElement>('Tài khoản nhận tiền');

  expect(account.value).toBe('b2');
  expect([...account.options].map((option) => option.value)).toEqual(['', 'b1', 'b2']);
});

test('FRPROP01_archiving asks first and explains a refusal', async () => {
  const { callsTo } = openApp('/properties/p1?tab=settings', {
    ...owner,
    'POST /properties/p1/archive': () =>
      problem(409, 'HAS_OPEN_CONTRACT', { title: 'Vẫn còn hợp đồng chưa kết thúc' }),
  });

  await press('Lưu trữ nhà trọ');
  expect(callsTo('/properties/p1/archive')).toHaveLength(0);
  await press('Lưu trữ');

  expect((await screen.findByRole('alert')).textContent).toContain('Vẫn còn hợp đồng');
});

// ---------- rooms

test('FRPROP02_rooms show their rent and status', async () => {
  openApp('/properties/p1', {
    ...owner,
    [`GET ${ROOMS}`]: () =>
      page([
        P101,
        { ...P101, id: 'r2', code: 'P102', status: 'OCCUPIED' },
        { ...P101, id: 'r3', code: 'P103', status: 'PENDING' },
        { ...P101, id: 'r4', code: 'P104', status: 'MAINTENANCE' },
      ]),
  });

  const rooms = await screen.findAllByRole('listitem');

  expect(rooms[0]?.textContent).toContain('P101');
  expect(rooms[0]?.textContent).toContain('2.500.000\u00a0₫');
  expect(rooms.map((room) => within(room).getByTestId('status').textContent)).toEqual([
    'Trống',
    'Đang ở',
    'Chờ nhận phòng',
    'Bảo trì',
  ]);
});

test('FRPROP02_a row of rooms is added in one call', async () => {
  const { callsTo } = openApp('/properties/p1', {
    ...owner,
    'POST /properties/p1/rooms': () => Response.json([], { status: 201 }),
  });

  await press('Thêm phòng');
  await fill({ 'Mã phòng': 'P101', 'Đến phòng': 'P103', Tầng: '1', 'Giá thuê': '2.500.000' });
  await press('Lưu');

  await waitFor(() => expect(callsTo('/properties/p1/rooms')).toHaveLength(1));
  expect(callsTo('/properties/p1/rooms')[0]?.body).toEqual({
    codes: ['P101', 'P102', 'P103'],
    floor: 1,
    baseRent: 2500000,
    maxOccupants: 4,
    note: null,
  });
  // The form closes and the list is loaded again
  await waitFor(() => expect(screen.queryByLabelText('Mã phòng')).toBeNull());
  expect(callsTo(ROOMS)).toHaveLength(2);
});

test('FRPROP02_a code that is taken is explained next to the field', async () => {
  openApp('/properties/p1', {
    ...owner,
    'POST /properties/p1/rooms': () =>
      problem(400, 'VALIDATION_ERROR', {
        errors: [{ field: 'codes', message: 'Nhà trọ này đã có phòng P102' }],
      }),
  });

  await press('Thêm phòng');
  await fill({ 'Mã phòng': 'P101', 'Đến phòng': 'P103', 'Giá thuê': '2500000' });
  await press('Lưu');

  expect(await screen.findByText('Nhà trọ này đã có phòng P102')).toBeTruthy();
});

test('FRPROP02_an impossible row is reported without a call', async () => {
  const { callsTo } = openApp('/properties/p1', owner);

  await press('Thêm phòng');
  await fill({ 'Mã phòng': 'P103', 'Đến phòng': 'P101', 'Giá thuê': '2500000' });
  await press('Lưu');

  expect(await screen.findByText(/Ví dụ từ P101 đến P110/)).toBeTruthy();
  expect(callsTo('/properties/p1/rooms')).toHaveLength(0);
});

test('FRPROP02_emptied fields of a room are removed', async () => {
  const { callsTo } = openApp('/properties/p1', {
    ...owner,
    'PATCH /rooms/r1': () => Response.json(P101),
  });

  await press('Sửa phòng P101');
  await fill({ Tầng: '', 'Ghi chú': '', 'Giá thuê': '2.600.000' });
  await press('Lưu');

  await waitFor(() => expect(callsTo('/rooms/r1')).toHaveLength(1));
  expect(callsTo('/rooms/r1')[0]?.body).toEqual({
    code: 'P101',
    floor: null,
    baseRent: 2600000,
    maxOccupants: 4,
    maintenance: false,
    note: null,
  });
});

// ---------- services and prices

test('FRPROP03_electricity is metered without being asked', async () => {
  const { callsTo } = openApp('/properties/p1?tab=services', {
    ...owner,
    [`GET ${SERVICES}`]: () => page([]),
    'POST /properties/p1/services': () => Response.json(ELECTRICITY, { status: 201 }),
  });
  expect(await screen.findByText(/Chưa có dịch vụ nào/)).toBeTruthy();

  await press('Thêm dịch vụ');
  await fill({ 'Loại dịch vụ': 'ELECTRICITY' });
  expect(screen.queryByLabelText('Cách tính')).toBeNull();
  await fill({ 'Áp dụng từ ngày': '2027-01-01', 'Đơn giá': '2.400' });
  await press('Lưu');

  await waitFor(() => expect(callsTo('/properties/p1/services')).toHaveLength(1));
  expect(callsTo('/properties/p1/services')[0]?.body).toEqual({
    name: 'Điện',
    kind: 'METERED',
    utility: 'ELECTRICITY',
    unit: 'kWh',
    price: { effectiveFrom: '2027-01-01', model: 'FLAT', unitPrice: 2400 },
  });
});

test('FRPROP03_other services choose how they are counted', async () => {
  const { callsTo } = openApp('/properties/p1?tab=services', {
    ...owner,
    'POST /properties/p1/services': () => Response.json(ELECTRICITY, { status: 201 }),
  });

  await press('Thêm dịch vụ');
  await fill({
    'Loại dịch vụ': 'OTHER',
    'Tên dịch vụ': 'Vệ sinh',
    'Cách tính': 'PER_PERSON',
    'Đơn vị': 'người',
    'Áp dụng từ ngày': '2027-01-01',
    'Đơn giá': '20.000',
  });
  expect(screen.queryByLabelText('Kiểu giá')).toBeNull();
  await press('Lưu');

  await waitFor(() => expect(callsTo('/properties/p1/services')).toHaveLength(1));
  expect(callsTo('/properties/p1/services')[0]?.body).toEqual({
    name: 'Vệ sinh',
    kind: 'PER_PERSON',
    utility: null,
    unit: 'người',
    price: { effectiveFrom: '2027-01-01', model: 'FLAT', unitPrice: 20000 },
  });
});

test('FRPROP04_tiers start with the government price of appendix E', async () => {
  const { callsTo } = openApp('/properties/p1?tab=services', {
    ...owner,
    'POST /services/s1/prices': () => Response.json(FLAT, { status: 201 }),
  });

  await press('Giá của Điện');
  await press('Thêm giá mới');
  await fill({ 'Áp dụng từ ngày': '2027-04-15', 'Kiểu giá': 'TIERED' });
  await fill({ 'Đơn giá bậc 5': '3.900' });
  await press('Lưu');

  await waitFor(() => expect(callsTo('/services/s1/prices')).toHaveLength(1));
  expect(callsTo('/services/s1/prices')[0]?.body).toEqual({
    effectiveFrom: '2027-04-15',
    model: 'TIERED',
    tiers: [
      { upTo: 100, price: 1901 },
      { upTo: 200, price: 2289 },
      { upTo: 400, price: 2894 },
      { upTo: 700, price: 3456 },
      { upTo: null, price: 3900 },
    ],
  });
});

test('FRPROP04_tiers can be removed, added and must rise', async () => {
  const { callsTo } = openApp('/properties/p1?tab=services', {
    ...owner,
    'POST /services/s1/prices': () => Response.json(FLAT, { status: 201 }),
  });
  await press('Giá của Điện');
  await press('Thêm giá mới');
  await fill({ 'Áp dụng từ ngày': '2027-04-15', 'Kiểu giá': 'TIERED' });
  await press('Xóa bậc 4');
  await press('Xóa bậc 3');
  await press('Xóa bậc 2');
  await press('Thêm bậc');

  await fill({ 'Bậc 2 đến': '50', 'Đơn giá bậc 2': '2.289' });
  await press('Lưu');
  expect(await screen.findByText('Phải lớn hơn bậc trước')).toBeTruthy();
  expect(callsTo('/services/s1/prices')).toHaveLength(0);

  await fill({ 'Bậc 2 đến': '150' });
  await press('Lưu');
  await waitFor(() => expect(callsTo('/services/s1/prices')).toHaveLength(1));
  expect(callsTo('/services/s1/prices')[0]?.body).toMatchObject({
    tiers: [
      { upTo: 100, price: 1901 },
      { upTo: 150, price: 2289 },
      { upTo: null, price: 3844 },
    ],
  });
});

test('BR24_the warning stands next to the price', async () => {
  openApp('/properties/p1?tab=services', {
    ...owner,
    [`GET ${SERVICES}`]: () =>
      page([
        {
          ...ELECTRICITY,
          currentPrice: { ...FLAT, unitPrice: 3500, warning: 'Cao hơn 2.518 đồng/kWh' },
        },
      ]),
  });

  const service = await screen.findByRole('listitem');

  expect(service.textContent).toContain('3.500\u00a0₫/kWh');
  expect(service.textContent).toContain('Cao hơn 2.518 đồng/kWh');
});

test('FRPROP03_a price in an issued invoice explains how to change it', async () => {
  const { callsTo } = openApp('/properties/p1?tab=services', {
    ...owner,
    'DELETE /prices/g1': () =>
      problem(409, 'PRICE_IN_USE', { detail: 'Muốn đổi giá, hãy thêm giá mới' }),
  });

  await press('Giá của Điện');
  await press('Xóa giá từ 01/01/2027');
  expect(callsTo('/prices/g1')).toHaveLength(0);
  await press('Xóa giá');

  expect((await screen.findByRole('alert')).textContent).toContain('hãy thêm giá mới');
});

test('FRPROP03_a price is corrected', async () => {
  const { callsTo } = openApp('/properties/p1?tab=services', {
    ...owner,
    'PATCH /prices/g1': () => Response.json(FLAT),
  });

  await press('Giá của Điện');
  await press('Sửa giá từ 01/01/2027');
  await fill({ 'Đơn giá': '2.350,5' });
  await press('Lưu');

  await waitFor(() => expect(callsTo('/prices/g1')).toHaveLength(1));
  expect(callsTo('/prices/g1')[0]?.body).toEqual({
    effectiveFrom: '2027-01-01',
    model: 'FLAT',
    unitPrice: 2350.5,
  });
});

test('FRPROP03_a price is deleted', async () => {
  const { callsTo } = openApp('/properties/p1?tab=services', {
    ...owner,
    'DELETE /prices/g1': noContent,
  });

  await press('Giá của Điện');
  await press('Xóa giá từ 01/01/2027');
  await press('Xóa giá');

  await waitFor(() => expect(callsTo('/prices/g1')).toHaveLength(1));
  expect(callsTo(PRICES)).toHaveLength(2);
});

test('FRPROP03_a service is renamed, stopped and used again', async () => {
  let active = true;
  const { callsTo } = openApp('/properties/p1?tab=services', {
    ...owner,
    [`GET ${SERVICES}`]: () => page([{ ...ELECTRICITY, active }]),
    'PATCH /services/s1': ({ body }) => {
      active = (body as { active?: boolean }).active ?? active;
      return Response.json({ ...ELECTRICITY, active });
    },
  });

  await press('Đổi tên Điện');
  await fill({ 'Tên dịch vụ': 'Điện sinh hoạt' });
  await press('Lưu');
  await press('Ngừng dùng Điện');
  await press('Ngừng dùng');
  await press('Dùng lại Điện');

  await waitFor(() => expect(callsTo('/services/s1')).toHaveLength(3));
  expect(callsTo('/services/s1').map((call) => call.body)).toEqual([
    { name: 'Điện sinh hoạt' },
    { active: false },
    { active: true },
  ]);
});

// ---------- who may see it

test('FRAUTH04_a tenant does not get to the pages of owners', async () => {
  const { router } = openApp('/properties', signedIn(TENANT));

  await heading('Hóa đơn của tôi');
  expect(router.state.location.pathname).toBe('/my');
});

test('SRS92_the owner finds every page in the menu', async () => {
  openApp('/', signedIn(OWNER));

  const menu = await screen.findByRole('navigation', { name: 'Trang quản lý' });

  expect(
    within(menu)
      .getAllByRole('link')
      .map((link) => link.getAttribute('href')),
  ).toEqual(['/', '/properties', '/tenants', '/bank-accounts']);
});
