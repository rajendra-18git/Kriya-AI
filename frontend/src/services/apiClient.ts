import type { ApiErrorPayload } from '../types';

const BASE_URL = (import.meta.env.VITE_API_BASE_URL as string | undefined) || '/api';

export class ApiError extends Error {
  status: number;
  code: string;
  fieldErrors?: Record<string, string>;

  constructor(status: number, code: string, message: string, fieldErrors?: Record<string, string>) {
    super(message);
    this.status = status;
    this.code = code;
    this.fieldErrors = fieldErrors;
  }
}

let onUnauthorizedCallback: (() => void) | null = null;
export function setUnauthorizedHandler(fn: () => void) {
  onUnauthorizedCallback = fn;
}

export function getStoredToken(): string | null {
  return localStorage.getItem('taskpilot_token');
}

/**
 * Silent fire-and-forget ping so Render's free tier starts waking up
 * while the user is reading the landing page or typing credentials.
 */
let warmupSent = false;
export function warmupBackend(): void {
  if (warmupSent) return;
  warmupSent = true;
  fetch(`${BASE_URL}/health`, { method: 'GET' }).catch(() => {});
}

export async function apiRequest<T>(
  path: string,
  options: RequestInit = {},
  auth = true
): Promise<T> {
  const headers = new Headers(options.headers);
  if (!(options.body instanceof FormData) && !headers.has('Content-Type')) {
    headers.set('Content-Type', 'application/json');
  }
  if (auth) {
    const token = getStoredToken();
    if (token) {
      headers.set('Authorization', `Bearer ${token}`);
    }
  }

  let response: Response;
  try {
    response = await fetch(`${BASE_URL}${path}`, { ...options, headers });
  } catch {
    warmupBackend();
    throw new ApiError(
      0,
      'NETWORK_ERROR',
      'The Kriya AI server is waking up (free-tier cold start). Please wait ~30 seconds and try again.'
    );
  }

  if (response.status === 401 && auth && onUnauthorizedCallback) {
    onUnauthorizedCallback();
  }

  if (response.status === 204) {
    return undefined as T;
  }

  let payload: unknown = null;
  const text = await response.text();
  if (text) {
    try {
      payload = JSON.parse(text);
    } catch {
      payload = null;
    }
  }

  if (!response.ok) {
    const err = payload as ApiErrorPayload | null;
    throw new ApiError(
      response.status,
      err?.error || 'API_ERROR',
      err?.message || `Request failed with status ${response.status}`,
      err?.fieldErrors
    );
  }

  return payload as T;
}
