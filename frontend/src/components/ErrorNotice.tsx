import { ApiError } from '../lib/api';

/** An error of the server: what happened, what to do, and the id that finds it in the log. */
export function ErrorNotice({ error }: { error: unknown }) {
  if (!error) return null;
  const { title, detail, traceId } =
    error instanceof ApiError
      ? error
      : { title: 'Không kết nối được máy chủ', detail: 'Kiểm tra mạng rồi thử lại', traceId: null };
  return (
    <div role="alert" className="rounded-lg border border-red-300 bg-red-50 p-3 text-red-900">
      <p className="font-medium">{title}</p>
      {detail && <p className="mt-1">{detail}</p>}
      {traceId && <p className="mt-1 text-sm break-all">Mã tra cứu: {traceId}</p>}
    </div>
  );
}
