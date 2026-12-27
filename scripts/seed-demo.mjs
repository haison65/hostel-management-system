// Creates the sample data of SRS appendix C through the API of the running app:
//   node scripts/seed-demo.mjs [address, by default http://localhost:5173]
// Running it again adds only what is missing. All names, addresses and numbers are made up.
// So far the catalog (P2). Contracts, invoices and payments follow with their phases.
import { randomBytes } from 'node:crypto';
import { existsSync, readFileSync, writeFileSync } from 'node:fs';

const address = process.argv[2] ?? 'http://localhost:5173';
const envFile = new URL('../.env', import.meta.url);

/** From the environment or .env. Made up and written to .env if there is none yet. */
function seedPassword() {
  if (process.env.SEED_PASSWORD) return process.env.SEED_PASSWORD;
  const env = existsSync(envFile) ? readFileSync(envFile, 'utf8') : '';
  const line = /^SEED_PASSWORD=(.*)$/m;
  const stored = line.exec(env)?.[1].trim();
  if (stored) return stored;
  const password = randomBytes(8).toString('hex');
  const entry = `SEED_PASSWORD=${password}`;
  const separator = env && !env.endsWith('\n') ? '\n' : '';
  writeFileSync(envFile, line.test(env) ? env.replace(line, entry) : `${env}${separator}${entry}\n`);
  return password;
}

async function send(method, path, body, token) {
  const response = await fetch(`${address}/api/v1${path}`, {
    method,
    headers: {
      'Content-Type': 'application/json',
      ...(token && { Authorization: `Bearer ${token}` }),
    },
    body: body && JSON.stringify(body),
  });
  const text = await response.text();
  if (!response.headers.get('Content-Type')?.includes('json')) {
    throw new Error(`${method} ${path}: máy chủ chưa sẵn sàng (HTTP ${response.status})`);
  }
  return { ok: response.ok, body: JSON.parse(text) };
}

const problem = (method, path, { title, detail, errors = [] }) =>
  new Error([`${method} ${path}: ${title}`, detail, ...errors.map((e) => `${e.field}: ${e.message}`)]
    .filter(Boolean)
    .join('. '));

/** Registers the owner, or logs in if the account is there from an earlier run. */
async function owner(email, fullName) {
  const password = seedPassword();
  const registered = await send('POST', '/auth/register', { email, fullName, password });
  if (!registered.ok && registered.body.code !== 'EMAIL_TAKEN') {
    throw problem('POST', '/auth/register', registered.body);
  }
  const session = await send('POST', '/auth/login', { email, password });
  if (!session.ok) {
    throw new Error(
      `Không đăng nhập được ${email}: ${session.body.title}. ` +
        'Tài khoản này được tạo với SEED_PASSWORD khác với giá trị hiện có trong .env.',
    );
  }
  const token = session.body.accessToken;
  const call = async (method, path, body) => {
    const answer = await send(method, path, body, token);
    if (!answer.ok) throw problem(method, path, answer.body);
    return answer.body;
  };
  const list = async (path) => (await call('GET', `${path}?page=0&size=100`)).items;
  return {
    list,
    /** Creates the entries that are not in the list yet, and returns all of them. */
    async ensure(path, key, wanted) {
      const missing = await list(path).then((items) => {
        const there = new Set(items.map((item) => item[key]));
        return wanted.filter((entry) => !there.has(entry[key]));
      });
      for (const entry of missing) await call('POST', path, entry);
      return list(path);
    },
    /** The same for rooms, which are created in rows (FR-PROP-02). */
    async ensureRooms(path, { codes, ...rest }) {
      const there = new Set((await list(path)).map((room) => room.code));
      const missing = codes.filter((code) => !there.has(code));
      if (missing.length > 0) await call('POST', path, { codes: missing, ...rest });
    },
  };
}

const flat = (effectiveFrom, unitPrice) => ({ effectiveFrom, model: 'FLAT', unitPrice });

// The prices of SRS 4.8. They start before 2027, so that the screens show them as current.
const START = '2026-12-01';
const SERVICES = [
  { name: 'Điện', kind: 'METERED', utility: 'ELECTRICITY', unit: 'kWh', price: flat(START, 2400) },
  { name: 'Nước', kind: 'METERED', utility: 'WATER', unit: 'm³', price: flat(START, 15000) },
  { name: 'Rác', kind: 'FIXED', utility: null, unit: 'tháng', price: flat(START, 30000) },
  { name: 'Internet', kind: 'FIXED', utility: null, unit: 'tháng', price: flat(START, 100000) },
  { name: 'Gửi xe', kind: 'FIXED', utility: null, unit: 'xe', price: flat(START, 80000) },
  { name: 'Vệ sinh', kind: 'PER_PERSON', utility: null, unit: 'người', price: flat(START, 20000) },
];

async function seed() {
  const first = await owner('chutro@example.com', 'Chủ trọ mẫu');
  const [account] = await first.ensure('/bank-accounts', 'accountNumber', [
    { bankBin: '970436', accountNumber: '0123456789', accountHolder: 'CHU TRO MAU' },
  ]);
  const properties = await first.ensure('/properties', 'name', [
    {
      name: 'Hoa Mai',
      address: '1 Đường Thử',
      billingDay: 1,
      dueDays: 5,
      bankAccountId: account.id,
    },
  ]);
  const hoaMai = `/properties/${properties.find(({ name }) => name === 'Hoa Mai').id}`;
  const rooms = `${hoaMai}/rooms`;
  await first.ensureRooms(rooms, {
    codes: ['P101', 'P102', 'P103', 'P104', 'P105', 'P106'],
    floor: 1,
    baseRent: 2500000,
  });
  await first.ensureRooms(rooms, {
    codes: ['P201', 'P202', 'P203', 'P204'],
    floor: 2,
    baseRent: 2000000,
  });
  await first.ensureRooms(rooms, { codes: ['P205'], floor: 2, baseRent: 3000000, maxOccupants: 6 });
  await first.ensureRooms(rooms, {
    codes: ['P206'],
    floor: 2,
    baseRent: 3000000,
    maintenance: true,
    note: 'Đang sửa điện nước',
  });
  const services = await first.ensure(`${hoaMai}/services`, 'name', SERVICES);
  // The price change in the example of BR-06
  const electricity = services.find(({ name }) => name === 'Điện');
  await first.ensure(`/services/${electricity.id}/prices`, 'effectiveFrom', [
    flat('2027-04-15', 2300),
  ]);
  const tenants = await first.ensure(
    '/tenants',
    'email',
    Array.from({ length: 12 }, (_, index) => {
      const number = String(index + 1).padStart(2, '0');
      return { fullName: `Người thuê ${number}`, email: `nguoithue${number}@example.com` };
    }),
  );

  // Another owner, to see that neither finds the data of the other (AT-01)
  const second = await owner('chutro2@example.com', 'Chủ trọ mẫu 2');
  const others = await second.ensure('/properties', 'name', [
    { name: 'Bình An', address: '2 Đường Thử' },
  ]);
  const binhAn = `/properties/${others.find(({ name }) => name === 'Bình An').id}/rooms`;
  await second.ensureRooms(binhAn, { codes: ['P101', 'P102'], floor: 1, baseRent: 2000000 });

  console.log(`Đã có dữ liệu mẫu tại ${address}`);
  console.log(
    `  chutro@example.com: nhà trọ Hoa Mai, ${(await first.list(rooms)).length} phòng, ` +
      `${services.length} dịch vụ, ${tenants.length} người thuê`,
  );
  console.log(`  chutro2@example.com: nhà trọ Bình An, ${(await second.list(binhAn)).length} phòng`);
  console.log('Mật khẩu của cả hai tài khoản là SEED_PASSWORD trong file .env');
}

try {
  await seed();
} catch (error) {
  const offline = error instanceof TypeError && error.message === 'fetch failed';
  console.error(offline ? `Không kết nối được ${address}. Ứng dụng đã chạy chưa?` : error.message);
  process.exitCode = 1;
}
