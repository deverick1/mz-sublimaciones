import { createAuthStore, type AuthApi, type TokenStorage } from '@/stores/authStore';

function createMemoryStorage(initial: Record<string, string> = {}): TokenStorage {
  const store = new Map<string, string>(Object.entries(initial));
  return {
    getItem: jest.fn(async (key: string) => store.get(key) ?? null),
    setItem: jest.fn(async (key: string, value: string) => {
      store.set(key, value);
    }),
    deleteItem: jest.fn(async (key: string) => {
      store.delete(key);
    }),
  };
}

describe('AuthStore (Fase 1)', () => {
  test('shouldPersistTokenAndHydrateSession_whenLoginSucceeds', async () => {
    // ARRANGE
    const storage = createMemoryStorage();
    const api: AuthApi = {
      login: jest.fn(async () => ({ token: 'jwt-123', nombre: 'Ana', rol: 'CLIENTE' as const })),
      register: jest.fn(),
      me: jest.fn(async () => ({
        id: 7,
        nombre: 'Ana',
        email: 'ana@mz.com',
        rol: 'CLIENTE' as const,
        activo: true,
      })),
      logout: jest.fn(async () => undefined),
    };
    const authStore = createAuthStore(storage, api);

    // ACT
    const user = await authStore.getState().login('ana@mz.com', 'secreto123');

    // ASSERT
    expect(storage.setItem).toHaveBeenCalledWith('mz_auth_token', 'jwt-123');
    expect(authStore.getState().token).toBe('jwt-123');
    expect(user.email).toBe('ana@mz.com');
    expect(authStore.getState().user?.rol).toBe('CLIENTE');
    expect(authStore.getState().status).toBe('authenticated');
  });

  test('shouldPersistTokenAndCreateSession_whenRegisterSucceeds', async () => {
    // ARRANGE
    const storage = createMemoryStorage();
    const api: AuthApi = {
      login: jest.fn(),
      register: jest.fn(async () => ({ token: 'jwt-reg-99', nombre: 'Luis', rol: 'CLIENTE' as const })),
      me: jest.fn(async () => ({
        id: 9,
        nombre: 'Luis',
        email: 'luis@mz.com',
        rol: 'CLIENTE' as const,
        activo: true,
      })),
      logout: jest.fn(async () => undefined),
    };
    const authStore = createAuthStore(storage, api);

    // ACT
    const user = await authStore.getState().register({
      nombre: 'Luis',
      apellido: 'Gómez',
      email: 'luis@mz.com',
      telefono: '3624001122',
      password: 'password123',
    });

    // ASSERT
    expect(storage.setItem).toHaveBeenCalledWith('mz_auth_token', 'jwt-reg-99');
    expect(user.nombre).toBe('Luis');
    expect(authStore.getState().status).toBe('authenticated');
  });

  test('shouldRestoreAuthenticatedUser_whenStoredTokenIsValidOnHydrate', async () => {
    // ARRANGE
    const storage = createMemoryStorage({ mz_auth_token: 'stored-valid-jwt' });
    const api: AuthApi = {
      login: jest.fn(),
      register: jest.fn(),
      me: jest.fn(async () => ({
        id: 12,
        nombre: 'Sofía',
        email: 'sofia@mz.com',
        rol: 'CLIENTE' as const,
        activo: true,
      })),
      logout: jest.fn(async () => undefined),
    };
    const authStore = createAuthStore(storage, api);

    // ACT
    await authStore.getState().hydrate();

    // ASSERT
    expect(authStore.getState().status).toBe('authenticated');
    expect(authStore.getState().token).toBe('stored-valid-jwt');
    expect(authStore.getState().user?.email).toBe('sofia@mz.com');
  });

  test('shouldClearStoredTokenAndSetGuestStatus_whenHydrateFailsWithExpiredToken', async () => {
    // ARRANGE
    const storage = createMemoryStorage({ mz_auth_token: 'expired-jwt' });
    const api: AuthApi = {
      login: jest.fn(),
      register: jest.fn(),
      me: jest.fn(async () => {
        throw new Error('Se requiere iniciar sesión');
      }),
      logout: jest.fn(async () => undefined),
    };
    const authStore = createAuthStore(storage, api);

    // ACT
    await authStore.getState().hydrate();

    // ASSERT
    expect(storage.deleteItem).toHaveBeenCalledWith('mz_auth_token');
    expect(authStore.getState().token).toBeNull();
    expect(authStore.getState().user).toBeNull();
    expect(authStore.getState().status).toBe('guest');
  });

  test('shouldClearSessionAndNotifyBackend_whenLogoutIsCalled', async () => {
    // ARRANGE
    const storage = createMemoryStorage({ mz_auth_token: 'active-jwt' });
    const api: AuthApi = {
      login: jest.fn(),
      register: jest.fn(),
      me: jest.fn(async () => ({
        id: 1,
        nombre: 'Ana',
        email: 'ana@mz.com',
        rol: 'CLIENTE' as const,
        activo: true,
      })),
      logout: jest.fn(async () => undefined),
    };
    const authStore = createAuthStore(storage, api);
    await authStore.getState().hydrate();

    // ACT
    await authStore.getState().logout();

    // ASSERT
    expect(api.logout).toHaveBeenCalledTimes(1);
    expect(storage.deleteItem).toHaveBeenCalledWith('mz_auth_token');
    expect(authStore.getState().token).toBeNull();
    expect(authStore.getState().user).toBeNull();
    expect(authStore.getState().status).toBe('guest');
  });
});
