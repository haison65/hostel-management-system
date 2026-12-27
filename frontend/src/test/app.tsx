import { QueryClientProvider } from '@tanstack/react-query';
import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { createMemoryRouter, RouterProvider } from 'react-router';
import { afterEach, vi } from 'vitest';
import { createQueryClient } from '../app/queryClient';
import { routes } from '../app/routes';
import { setAccessToken } from '../lib/api';

export interface Call {
  method: string;
  path: string;
  body: unknown;
  token: string | null;
}

/** Answers by "METHOD /path". A call that is not listed fails the test. */
export type FakeServer = Record<string, (call: Call) => Response | Promise<Response>>;

export const OWNER = { id: 'o1', email: 'chutro@example.com', fullName: 'Chủ Trọ', role: 'OWNER' };
export const TENANT = {
  id: 't1',
  email: 'nguoithue01@example.com',
  fullName: 'Người thuê 01',
  role: 'TENANT',
};

export const noContent = () => new Response(null, { status: 204 });
export const token = (accessToken: string) => () => Response.json({ accessToken });

export function problem(status: number, code: string, rest: object = {}) {
  return Response.json(
    { status, code, title: `title of ${code}`, traceId: 'trace-1', ...rest },
    { status, headers: { 'Content-Type': 'application/problem+json' } },
  );
}

/** One page of a list (SRS 7.1). */
export const page = (items: object[], rest: object = {}) =>
  Response.json({ items, page: 0, size: 20, total: items.length, ...rest });

const unexpected: string[] = [];

export function fakeServer(server: FakeServer) {
  const calls: Call[] = [];
  vi.stubGlobal('fetch', async (url: string, init: RequestInit = {}) => {
    const call: Call = {
      method: init.method ?? 'GET',
      path: url.replace('/api/v1', ''),
      body: typeof init.body === 'string' ? JSON.parse(init.body) : undefined,
      token: new Headers(init.headers).get('Authorization')?.replace('Bearer ', '') ?? null,
    };
    calls.push(call);
    const answer = server[`${call.method} ${call.path}`];
    if (!answer) {
      unexpected.push(`${call.method} ${call.path}`);
      throw new TypeError('Failed to fetch');
    }
    return answer(call);
  });
  return calls;
}

/** What the server answers to a browser without a session. */
export const visitor: FakeServer = {
  'POST /auth/refresh': () => problem(401, 'UNAUTHENTICATED'),
};

/** What the server answers to a browser that still has the cookie of this account. */
export const signedIn = (account: object): FakeServer => ({
  'POST /auth/refresh': token('access-1'),
  'GET /me': () => Response.json(account),
});

export function openApp(path: string, server: FakeServer) {
  const calls = fakeServer(server);
  const queryClient = createQueryClient();
  const router = createMemoryRouter(routes, { initialEntries: [path] });
  render(
    <QueryClientProvider client={queryClient}>
      <RouterProvider router={router} />
    </QueryClientProvider>,
  );
  return {
    calls,
    queryClient,
    router,
    callsTo: (path: string) => calls.filter((call) => call.path === path),
  };
}

export async function fill(fields: Record<string, string>) {
  for (const [label, value] of Object.entries(fields)) {
    fireEvent.change(await screen.findByLabelText(label), { target: { value } });
  }
}

export async function press(name: string) {
  fireEvent.click(await screen.findByRole('button', { name }));
}

export async function tick(label: string) {
  fireEvent.click(await screen.findByLabelText(label));
}

export const heading = (name: string) => screen.findByRole('heading', { level: 1, name });

afterEach(() => {
  cleanup();
  vi.unstubAllGlobals();
  setAccessToken(null);
  const calls = unexpected.splice(0);
  if (calls.length > 0) throw new Error(`Unexpected calls: ${calls.join(', ')}`);
});
