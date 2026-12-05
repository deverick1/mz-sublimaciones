import {
  ApiError,
  apiRequest,
  checkBackendHealth,
  configureApiClient,
  resolveAssetUrl,
} from '@/api/client';

describe('API Client (Fase 0)', () => {
  const originalFetch = globalThis.fetch;

  beforeEach(() => {
    configureApiClient({
      baseUrl: 'http://192.168.1.20:8080',
      getToken: () => null,
      onUnauthorized: undefined,
    });
  });

  afterEach(() => {
    globalThis.fetch = originalFetch;
    jest.restoreAllMocks();
  });

  test('shouldResolveRelativeStoragePathAgainstBaseUrl_whenAssetPathStartsWithSlash', () => {
    // ARRANGE
    const relativePath = '/storage/public/portadas/remera-blanca.jpg';

    // ACT
    const resolved = resolveAssetUrl(relativePath, 'http://192.168.1.20:8080/');

    // ASSERT
    expect(resolved).toBe('http://192.168.1.20:8080/storage/public/portadas/remera-blanca.jpg');
  });

  test('shouldPreserveAbsoluteHttpsUrl_whenAssetPathIsAlreadyAbsolute', () => {
    // ARRANGE
    const externalUrl = 'https://cdn.mzsublimaciones.com/portada.webp';

    // ACT
    const resolved = resolveAssetUrl(externalUrl, 'http://192.168.1.20:8080');

    // ASSERT
    expect(resolved).toBe(externalUrl);
  });

  test('shouldReturnNull_whenAssetPathIsNullOrBlank', () => {
    // ARRANGE
    const emptyValues = [null, undefined, '', '   '];

    // ACT
    const results = emptyValues.map((value) => resolveAssetUrl(value));

    // ASSERT
    expect(results).toEqual([null, null, null, null]);
  });

  test('shouldAttachBearerHeader_whenTokenProviderReturnsJwt', async () => {
    // ARRANGE
    const fetchMock = jest.fn().mockResolvedValue({
      ok: true,
      status: 200,
      headers: new Headers({ 'content-type': 'application/json' }),
      json: async () => ({ id: 7, nombre: 'Ana', email: 'ana@mz.com', rol: 'CLIENTE', activo: true }),
    });
    globalThis.fetch = fetchMock as unknown as typeof fetch;
    configureApiClient({
      baseUrl: 'http://192.168.1.20:8080',
      getToken: () => 'jwt-mobile-abc',
    });

    // ACT
    const data = await apiRequest<{ email: string }>('/api/auth/me');

    // ASSERT
    expect(data.email).toBe('ana@mz.com');
    expect(fetchMock).toHaveBeenCalledWith(
      'http://192.168.1.20:8080/api/auth/me',
      expect.objectContaining({
        headers: expect.objectContaining({
          Authorization: 'Bearer jwt-mobile-abc',
          Accept: 'application/json',
        }),
      })
    );
  });

  test('shouldInvokeUnauthorizedCallbackAndThrowApiError_whenServerResponds401', async () => {
    // ARRANGE
    const onUnauthorized = jest.fn();
    const fetchMock = jest.fn().mockResolvedValue({
      ok: false,
      status: 401,
      headers: new Headers({ 'content-type': 'application/json' }),
      json: async () => ({ error: 'Se requiere iniciar sesión' }),
    });
    globalThis.fetch = fetchMock as unknown as typeof fetch;
    configureApiClient({
      baseUrl: 'http://192.168.1.20:8080',
      getToken: () => 'expired-token',
      onUnauthorized,
    });

    // ACT & ASSERT
    await expect(apiRequest('/api/cliente/datos')).rejects.toMatchObject({
      name: 'ApiError',
      status: 401,
      message: 'Se requiere iniciar sesión',
    } satisfies Partial<ApiError>);
    expect(onUnauthorized).toHaveBeenCalledTimes(1);
  });

  test('shouldReturnHealthPayload_whenBackendHealthEndpointRespondsUp', async () => {
    // ARRANGE
    const fetchMock = jest.fn().mockResolvedValue({
      ok: true,
      status: 200,
      headers: new Headers({ 'content-type': 'application/json' }),
      json: async () => ({
        status: 'UP',
        service: 'mz-sublimaciones',
        version: '3.1',
        timestamp: '2026-12-03T20:30:00Z',
      }),
    });
    globalThis.fetch = fetchMock as unknown as typeof fetch;

    // ACT
    const health = await checkBackendHealth();

    // ASSERT
    expect(health.status).toBe('UP');
    expect(health.service).toBe('mz-sublimaciones');
  });
});
