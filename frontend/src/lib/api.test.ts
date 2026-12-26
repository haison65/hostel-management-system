import { expect, test, vi } from 'vitest';
import { fakeServer, problem, token } from '../test/app';
import { api, ApiError, setAccessToken } from './api';

const failure = (promise: Promise<unknown>) =>
  promise.then(
    () => expect.fail('The call succeeded'),
    (error: unknown) => error as ApiError,
  );

test('FRAUTH02_sends the access token and the body as JSON', async () => {
  const calls = fakeServer({ 'POST /things': () => Response.json({ id: 1 }) });
  setAccessToken('access-1');

  expect(await api('POST', '/things', { name: 'a' })).toEqual({ id: 1 });

  expect(calls).toEqual([
    { method: 'POST', path: '/things', body: { name: 'a' }, token: 'access-1' },
  ]);
});

test('FRAUTH02_parallel calls with an expired token refresh once and are sent again', async () => {
  const thing = ({ token }: { token: string | null }) =>
    token === 'access-2' ? Response.json('ok') : problem(401, 'UNAUTHENTICATED');
  const calls = fakeServer({
    'GET /a': thing,
    'GET /b': thing,
    'POST /auth/refresh': token('access-2'),
  });
  setAccessToken('access-1');

  expect(await Promise.all([api('GET', '/a'), api('GET', '/b')])).toEqual(['ok', 'ok']);

  // A second refresh with the same cookie would look like a stolen token to the server
  expect(calls.filter((call) => call.path === '/auth/refresh')).toHaveLength(1);
});

test('FRAUTH02_tabs refresh one after the other', async () => {
  let held = false;
  const request = vi.fn(async (_name: string, work: () => Promise<unknown>) => {
    held = true;
    const result = await work();
    held = false;
    return result;
  });
  vi.stubGlobal('navigator', { locks: { request } });
  const heldDuringRefresh: boolean[] = [];
  fakeServer({
    'GET /a': ({ token }) =>
      token === 'access-2' ? Response.json('ok') : problem(401, 'UNAUTHENTICATED'),
    'POST /auth/refresh': () => {
      heldDuringRefresh.push(held);
      return token('access-2')();
    },
  });

  await api('GET', '/a');

  expect(heldDuringRefresh).toEqual([true]);
});

test('FRAUTH02_a refused refresh ends in UNAUTHENTICATED and forgets the token', async () => {
  const calls = fakeServer({
    'GET /a': () => problem(401, 'UNAUTHENTICATED'),
    'POST /auth/refresh': () => problem(401, 'UNAUTHENTICATED'),
  });
  setAccessToken('access-1');

  expect((await failure(api('GET', '/a'))).code).toBe('UNAUTHENTICATED');
  await failure(api('GET', '/a'));

  expect(calls.map((call) => call.token)).toEqual(['access-1', null, null, null]);
});

test('FRAUTH02_a server error during the refresh does not end the session', async () => {
  fakeServer({
    'GET /a': () => problem(401, 'UNAUTHENTICATED'),
    'POST /auth/refresh': () => problem(500, 'INTERNAL_SERVER_ERROR'),
  });
  setAccessToken('access-1');

  expect((await failure(api('GET', '/a'))).status).toBe(500);
});

test('FRAUTH02_a wrong password does not trigger a refresh', async () => {
  const calls = fakeServer({ 'POST /auth/login': () => problem(401, 'INVALID_CREDENTIALS') });

  expect((await failure(api('POST', '/auth/login', {}))).code).toBe('INVALID_CREDENTIALS');

  expect(calls).toHaveLength(1);
});

test('an error keeps everything the user or the developer needs', async () => {
  const errors = [{ field: 'email', message: 'Email không đúng định dạng' }];
  fakeServer({ 'GET /a': () => problem(400, 'VALIDATION_ERROR', { detail: 'Chi tiết', errors }) });

  expect(await failure(api('GET', '/a'))).toMatchObject({
    status: 400,
    code: 'VALIDATION_ERROR',
    title: 'title of VALIDATION_ERROR',
    detail: 'Chi tiết',
    traceId: 'trace-1',
    errors,
  });
});

test('an error page of the proxy still becomes a readable error', async () => {
  fakeServer({ 'GET /a': () => new Response('<html>', { status: 502 }) });

  expect((await failure(api('GET', '/a'))).title).toBe('Máy chủ đang gặp sự cố');
});
