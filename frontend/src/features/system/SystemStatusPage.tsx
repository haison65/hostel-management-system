import { useQuery } from '@tanstack/react-query';

interface Health {
  status: string;
  components?: Record<string, { status: string }>;
}

async function fetchHealth(): Promise<Health> {
  const response = await fetch('/actuator/health');
  // 503 is a valid answer: the server is running but one of its parts is down
  if (!response.ok && response.status !== 503) {
    throw new Error(`HTTP ${response.status}`);
  }
  return response.json();
}

/** Placeholder until the real screens arrive: proves browser, server and database are connected. */
export function SystemStatusPage() {
  const health = useQuery({
    queryKey: ['health'],
    queryFn: fetchHealth,
    refetchInterval: 5000,
    retry: false,
  });

  return (
    <main className="mx-auto max-w-md p-6 text-slate-900">
      <h1 className="text-2xl font-semibold">Quản lý phòng trọ</h1>
      <h2 className="mt-6 text-lg font-medium">Trạng thái hệ thống</h2>
      {health.isPending && <p role="status">Đang kiểm tra…</p>}
      {health.isError && (
        <p role="alert" className="text-red-700">
          Không kết nối được máy chủ. Trang sẽ tự thử lại.
        </p>
      )}
      {health.isSuccess && (
        <dl className="mt-2 divide-y divide-slate-200">
          <StatusRow label="Máy chủ" up />
          <StatusRow label="Cơ sở dữ liệu" up={health.data.components?.['db']?.status === 'UP'} />
        </dl>
      )}
    </main>
  );
}

function StatusRow({ label, up }: { label: string; up: boolean }) {
  return (
    <div className="flex justify-between py-2">
      <dt>{label}</dt>
      <dd className={up ? 'text-green-700' : 'text-red-700'}>{up ? 'Hoạt động' : 'Mất kết nối'}</dd>
    </div>
  );
}
