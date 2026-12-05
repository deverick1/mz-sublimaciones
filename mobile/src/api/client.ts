import { ENV, normalizeBaseUrl } from '@/config/env';

export interface BackendHealthDto {
  status: string;
  service: string;
  version: string;
  timestamp: string;
}

export interface TallerPublicoDto {
  address: string;
  lat: number;
  lng: number;
  zoom: number;
  openStreetMapUrl: string;
  googleMapsUrl: string;
}

export class ApiError extends Error {
  readonly status: number;
  readonly payload: unknown;

  constructor(status: number, message: string, payload?: unknown) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.payload = payload;
  }
}

interface ApiClientConfig {
  baseUrl: string;
  getToken: () => string | null;
  onUnauthorized?: () => void;
}

const config: ApiClientConfig = {
  baseUrl: ENV.apiBaseUrl,
  getToken: () => null,
  onUnauthorized: undefined,
};

export function configureApiClient(next: Partial<ApiClientConfig>): void {
  if (next.baseUrl !== undefined) {
    config.baseUrl = normalizeBaseUrl(next.baseUrl);
  }
  if (next.getToken !== undefined) {
    config.getToken = next.getToken;
  }
  if ('onUnauthorized' in next) {
    config.onUnauthorized = next.onUnauthorized;
  }
}

export function getApiBaseUrl(): string {
  return config.baseUrl;
}

export function resolveAssetUrl(
  rawPath: string | null | undefined,
  baseUrlOverride?: string
): string | null {
  if (!rawPath) {
    return null;
  }
  const trimmed = rawPath.trim();
  if (!trimmed) {
    return null;
  }
  if (/^https?:\/\//i.test(trimmed) || trimmed.startsWith('data:') || trimmed.startsWith('file:')) {
    return trimmed;
  }
  const base = normalizeBaseUrl(baseUrlOverride ?? config.baseUrl);
  const path = trimmed.startsWith('/') ? trimmed : `/${trimmed}`;
  return `${base}${path}`;
}

export interface ApiRequestOptions extends Omit<RequestInit, 'headers'> {
  headers?: Record<string, string>;
  skipAuth?: boolean;
}

export async function apiRequest<T>(path: string, options: ApiRequestOptions = {}): Promise<T> {
  const { headers: customHeaders = {}, skipAuth = false, ...rest } = options;
  const url = /^https?:\/\//i.test(path)
    ? path
    : `${config.baseUrl}${path.startsWith('/') ? path : `/${path}`}`;

  const headers: Record<string, string> = {
    Accept: 'application/json',
    ...customHeaders,
  };

  if (rest.body && !(rest.body instanceof FormData) && !headers['Content-Type']) {
    headers['Content-Type'] = 'application/json';
  }

  if (!skipAuth) {
    const token = config.getToken();
    if (token) {
      headers.Authorization = `Bearer ${token}`;
    }
  }

  const response = await fetch(url, {
    ...rest,
    headers,
  });

  if (response.status === 204) {
    return undefined as T;
  }

  const contentType = response.headers.get('content-type') ?? '';
  const isJson = contentType.toLowerCase().includes('application/json');
  const payload = isJson ? await response.json().catch(() => null) : await response.text().catch(() => null);

  if (!response.ok) {
    if (response.status === 401 && config.onUnauthorized) {
      config.onUnauthorized();
    }
    const message =
      (payload && typeof payload === 'object' && 'error' in payload && typeof payload.error === 'string'
        ? payload.error
        : null) ||
      (payload && typeof payload === 'object' && 'message' in payload && typeof payload.message === 'string'
        ? payload.message
        : null) ||
      `Error HTTP ${response.status}`;
    throw new ApiError(response.status, message, payload);
  }

  return payload as T;
}

export function checkBackendHealth(): Promise<BackendHealthDto> {
  return apiRequest<BackendHealthDto>('/api/publico/health', { skipAuth: true });
}

export function fetchTallerPublico(): Promise<TallerPublicoDto> {
  return apiRequest<TallerPublicoDto>('/api/publico/taller', { skipAuth: true });
}
