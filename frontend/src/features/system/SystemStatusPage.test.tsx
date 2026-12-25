import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { cleanup, render, screen } from '@testing-library/react';
import { afterEach, expect, test, vi } from 'vitest';
import { SystemStatusPage } from './SystemStatusPage';

afterEach(() => {
  cleanup();
  vi.unstubAllGlobals();
});

function renderWith(fetchStub: () => Promise<Response>) {
  vi.stubGlobal('fetch', fetchStub);
  render(
    <QueryClientProvider client={new QueryClient()}>
      <SystemStatusPage />
    </QueryClientProvider>,
  );
}

function healthResponse(httpStatus: number, db: string) {
  return Response.json({ status: db, components: { db: { status: db } } }, { status: httpStatus });
}

test('shows the loading state', () => {
  renderWith(() => new Promise(() => {}));
  expect(screen.getByRole('status').textContent).toBe('Đang kiểm tra…');
});

test('shows server and database up', async () => {
  renderWith(async () => healthResponse(200, 'UP'));
  expect(await screen.findAllByText('Hoạt động')).toHaveLength(2);
});

test('shows the database down while the server answers 503', async () => {
  renderWith(async () => healthResponse(503, 'DOWN'));
  expect(await screen.findByText('Mất kết nối')).toBeTruthy();
  expect(screen.getAllByText('Hoạt động')).toHaveLength(1);
});

test('shows an error when the server is unreachable', async () => {
  renderWith(async () => new Response('Bad Gateway', { status: 502 }));
  expect((await screen.findByRole('alert')).textContent).toContain('Không kết nối được máy chủ');
});
