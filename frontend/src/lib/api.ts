interface FieldError {
  field: string;
  message: string;
}

/** The body of every error (SRS 7.1). */
interface Problem {
  status: number;
  code: string;
  title: string;
  detail?: string;
  traceId?: string;
  errors?: FieldError[];
}

export class ApiError extends Error {
  readonly status: number;
  readonly code: string;
  readonly title: string;
  readonly detail?: string;
  readonly traceId?: string;
  readonly errors: FieldError[];

  constructor(problem: Problem) {
    super(problem.title);
    this.status = problem.status;
    this.code = problem.code;
    this.title = problem.title;
    this.detail = problem.detail;
    this.traceId = problem.traceId;
    this.errors = problem.errors ?? [];
  }
}

export const isUnauthenticated = (error: unknown) =>
  error instanceof ApiError && error.code === 'UNAUTHENTICATED';

// In memory only, where scripts of other sites and later visitors cannot find it. After a reload
// the refresh cookie brings a new one.
let accessToken: string | null = null;

export function setAccessToken(token: string | null) {
  accessToken = token;
}

/**
 * Calls the API. An expired access token is replaced once without the caller noticing. If that
 * fails too, the error is UNAUTHENTICATED: the session is over.
 */
export async function api<T>(method: string, path: string, body?: unknown): Promise<T> {
  try {
    return await send<T>(method, path, body);
  } catch (error) {
    if (!isUnauthenticated(error)) throw error;
    await refresh();
    return send<T>(method, path, body);
  }
}

async function send<T>(method: string, path: string, body?: unknown): Promise<T> {
  const headers = new Headers();
  if (accessToken) headers.set('Authorization', `Bearer ${accessToken}`);
  if (body !== undefined) headers.set('Content-Type', 'application/json');
  const response = await fetch(`/api/v1${path}`, { method, headers, body: JSON.stringify(body) });
  if (!response.ok) throw await readError(response);
  return response.status === 204 ? (undefined as T) : response.json();
}

async function readError(response: Response): Promise<ApiError> {
  if (response.headers.get('Content-Type')?.includes('problem+json')) {
    return new ApiError(await response.json());
  }
  // Not from the API: the proxy answers like this while the server is down
  return new ApiError({
    status: response.status,
    code: 'BAD_GATEWAY',
    title: 'Máy chủ đang gặp sự cố',
  });
}

let refreshing: Promise<void> | null = null;

/**
 * Exchanges the refresh cookie for a new access token. A cookie works once, and using it twice
 * ends the session (FR-AUTH-02), so calls share one exchange and tabs wait for each other.
 */
export function refresh(): Promise<void> {
  refreshing ??= oneTabAtATime(exchange).finally(() => (refreshing = null));
  return refreshing;
}

async function exchange() {
  accessToken = null;
  accessToken = (await send<{ accessToken: string }>('POST', '/auth/refresh')).accessToken;
}

function oneTabAtATime(work: () => Promise<void>): Promise<void> {
  // The browser offers locks on HTTPS and localhost only
  return navigator.locks ? navigator.locks.request('qlpt-refresh', work) : work();
}
