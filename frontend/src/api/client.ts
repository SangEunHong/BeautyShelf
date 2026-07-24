const API_BASE_URL = (import.meta.env.VITE_API_BASE_URL ?? '').trim().replace(/\/+$/, '');
const ACCESS_TOKEN_KEY = 'beautyshelf.accessToken';
const AUTH_USER_KEY = 'beautyshelf.user';
const AUTH_NOTICE_KEY = 'beautyshelf.authNotice';

export type ApiError = {
  code: string;
  message: string;
  details: string[];
};

export type ApiResponse<T> = {
  success: boolean;
  data: T;
  error: ApiError | null;
  timestamp: string;
};

export class ApiRequestError extends Error {
  readonly code: string;
  readonly status: number;

  constructor(code: string, message: string, status: number) {
    super(message);
    this.name = 'ApiRequestError';
    this.code = code;
    this.status = status;
  }
}

export async function getApi<T>(path: string): Promise<T> {
  return requestApi<T>(path, { method: 'GET' });
}

export async function postApi<T, B>(path: string, body: B, requestOptions: RequestOptions = {}): Promise<T> {
  return requestApi<T>(
    path,
    {
      method: 'POST',
      body: JSON.stringify(body),
    },
    requestOptions,
  );
}

export async function postPublicApi<T, B>(path: string, body: B): Promise<T> {
  return requestApi<T>(
    path,
    {
      method: 'POST',
      body: JSON.stringify(body),
    },
    { skipAuth: true, skipUnauthorizedRedirect: true },
  );
}

export async function patchApi<T, B>(path: string, body: B): Promise<T> {
  return requestApi<T>(path, {
    method: 'PATCH',
    body: JSON.stringify(body),
  });
}

export async function deleteApi<T>(path: string): Promise<T> {
  return requestApi<T>(path, { method: 'DELETE' });
}

export function getAccessToken() {
  return localStorage.getItem(ACCESS_TOKEN_KEY);
}

export function setAccessToken(token: string) {
  localStorage.setItem(ACCESS_TOKEN_KEY, token);
}

export function clearAccessToken() {
  localStorage.removeItem(ACCESS_TOKEN_KEY);
}

type RequestOptions = {
  skipAuth?: boolean;
  skipUnauthorizedRedirect?: boolean;
};

async function requestApi<T>(path: string, options: RequestInit, requestOptions: RequestOptions = {}): Promise<T> {
  const headers = new Headers(options.headers);
  headers.set('Content-Type', 'application/json');

  const accessToken = getAccessToken();
  if (accessToken && !requestOptions.skipAuth) {
    headers.set('Authorization', `Bearer ${accessToken}`);
  }

  const response = await fetch(`${API_BASE_URL}${path}`, {
    ...options,
    headers,
  });
  const responseText = await response.text();
  const body = responseText ? (JSON.parse(responseText) as ApiResponse<T>) : null;

  if (!response.ok || (body !== null && !body.success)) {
    const accountStatusBlocked = response.status === 403
      && (body?.error?.code === 'ACCOUNT_SUSPENDED' || body?.error?.code === 'ACCOUNT_WITHDRAWN');
    if ((response.status === 401 || accountStatusBlocked)
      && !requestOptions.skipUnauthorizedRedirect
      && !window.location.pathname.startsWith('/login')) {
      clearAccessToken();
      localStorage.removeItem(AUTH_USER_KEY);
      if (accountStatusBlocked) {
        sessionStorage.setItem(
          AUTH_NOTICE_KEY,
          body?.error?.code === 'ACCOUNT_SUSPENDED'
            ? '이용이 제한된 계정입니다.'
            : '탈퇴한 계정입니다.',
        );
      }
      window.location.href = '/login';
    }
    throw new ApiRequestError(
      body?.error?.code ?? 'API_REQUEST_FAILED',
      body?.error?.message ?? 'API request failed.',
      response.status,
    );
  }

  return body?.data as T;
}
