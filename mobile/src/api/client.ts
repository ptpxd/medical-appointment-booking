import { Platform } from 'react-native';

import { ApiError, type AlternativeSlot, type ApiErrorType } from './types';

/**
 * A backend címe: `EXPO_PUBLIC_API_URL`, különben weben és iOS-szimulátoron `http://localhost:8080`,
 * Android emulátoron `http://10.0.2.2:8080` (az emulátorból ez a gazdagép).
 */
export function apiBaseUrl(): string {
  const configured = process.env.EXPO_PUBLIC_API_URL?.trim();
  if (configured) return configured.replace(/\/+$/, '');
  return Platform.OS === 'android' ? 'http://10.0.2.2:8080' : 'http://localhost:8080';
}

const DEFAULT_MESSAGES: Record<ApiErrorType, string> = {
  validation: 'A megadott adatok hiányosak vagy hibásak.',
  'not-found': 'A keresett adat nem található, vagy a hivatkozás nem érvényes.',
  conflict: 'A művelet ütközik egy közben történt változással.',
  'too-many-requests': 'Túl sok kérés érkezett. Kérjük, próbálja újra később.',
  unavailable: 'A szolgáltatás most nem érhető el. Kérjük, próbálja újra később.',
  unauthorized: 'Ehhez a művelethez be kell jelentkezni.',
  forbidden: 'Ehhez a művelethez nincs jogosultság.',
  internal: 'Váratlan hiba történt. Kérjük, próbálja újra később.',
  network: 'A kiszolgáló nem érhető el. Ellenőrizze az internetkapcsolatot, és próbálja újra.',
};

export function defaultMessage(type: ApiErrorType): string {
  return DEFAULT_MESSAGES[type];
}

const KNOWN_TYPES = Object.keys(DEFAULT_MESSAGES) as ApiErrorType[];

function typeFromStatus(status: number): ApiErrorType {
  if (status === 400 || status === 413 || status === 422) return 'validation';
  if (status === 401) return 'unauthorized';
  if (status === 403) return 'forbidden';
  if (status === 404) return 'not-found';
  if (status === 409) return 'conflict';
  if (status === 429) return 'too-many-requests';
  if (status === 503) return 'unavailable';
  return 'internal';
}

/** problem+json (RFC 9457) → ApiError; a típus a `urn:idopontfoglalo:problem:<típus>` utolsó tagja. */
export function toApiError(status: number, body: unknown): ApiError {
  const problem = (body && typeof body === 'object' ? body : {}) as Record<string, unknown>;
  const urnType = typeof problem.type === 'string' ? problem.type.split(':').pop() : undefined;
  const type = KNOWN_TYPES.includes(urnType as ApiErrorType) ? (urnType as ApiErrorType) : typeFromStatus(status);
  const fieldErrors: Record<string, string> = {};
  if (Array.isArray(problem.errors)) {
    for (const error of problem.errors as { field?: unknown; message?: unknown }[]) {
      if (typeof error?.field === 'string' && typeof error?.message === 'string' && !fieldErrors[error.field]) {
        fieldErrors[error.field] = error.message;
      }
    }
  }
  const alternatives = Array.isArray(problem.alternatives) ? (problem.alternatives as AlternativeSlot[]) : [];
  const title = typeof problem.title === 'string' ? problem.title : 'Hiba';
  const detail = typeof problem.detail === 'string' && problem.detail ? problem.detail : DEFAULT_MESSAGES[type];
  return new ApiError(status, type, title, detail, fieldErrors, alternatives);
}

export interface RequestOptions {
  method?: 'GET' | 'POST' | 'DELETE';
  body?: unknown;
  headers?: Record<string, string>;
  query?: Record<string, string | undefined | null>;
}

/** JSON-kérés a backend felé; nem 2xx válasznál vagy hálózati hibánál ApiError-t dob. */
export async function request<T>(path: string, options: RequestOptions = {}): Promise<T> {
  const query = Object.entries(options.query ?? {})
    .filter(([, value]) => value !== undefined && value !== null && value !== '')
    .map(([key, value]) => `${encodeURIComponent(key)}=${encodeURIComponent(value as string)}`)
    .join('&');
  const url = `${apiBaseUrl()}${path}${query ? `?${query}` : ''}`;
  const headers: Record<string, string> = { Accept: 'application/json, application/problem+json', ...options.headers };
  if (options.body !== undefined) headers['Content-Type'] = 'application/json';

  let response: Response;
  try {
    response = await fetch(url, {
      method: options.method ?? 'GET',
      headers,
      body: options.body === undefined ? undefined : JSON.stringify(options.body),
    });
  } catch {
    throw new ApiError(0, 'network', 'Nincs kapcsolat', DEFAULT_MESSAGES.network);
  }

  const text = await response.text();
  let parsed: unknown = null;
  if (text) {
    try {
      parsed = JSON.parse(text);
    } catch {
      parsed = null;
    }
  }
  if (!response.ok) throw toApiError(response.status, parsed);
  return parsed as T;
}
