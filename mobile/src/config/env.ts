export function normalizeBaseUrl(raw?: string | null): string {
  const value = (raw ?? '').trim();
  if (!value) {
    return 'http://192.168.1.20:8080';
  }
  return value.replace(/\/+$/, '');
}

export const ENV = {
  apiBaseUrl: normalizeBaseUrl(process.env.EXPO_PUBLIC_API_BASE_URL),
} as const;
