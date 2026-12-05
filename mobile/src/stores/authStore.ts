import * as SecureStore from 'expo-secure-store';
import { create, type StoreApi, type UseBoundStore } from 'zustand';

import { configureApiClient } from '@/api/client';
import { fetchCurrentSession, loginApi, logoutApi, registerApi } from '@/api/endpoints';
import type { AuthResponse, AuthSessionDto, RegistroRequest } from '@/api/types';

export const AUTH_TOKEN_KEY = 'mz_auth_token';

export type AuthStatus = 'loading' | 'authenticated' | 'guest';

export interface TokenStorage {
  getItem: (key: string) => Promise<string | null>;
  setItem: (key: string, value: string) => Promise<void>;
  deleteItem: (key: string) => Promise<void>;
}

export interface AuthApi {
  login: (email: string, password: string) => Promise<AuthResponse>;
  register: (payload: RegistroRequest) => Promise<AuthResponse>;
  me: (token?: string) => Promise<AuthSessionDto>;
  logout: () => Promise<void>;
}

export interface AuthState {
  status: AuthStatus;
  token: string | null;
  user: AuthSessionDto | null;
  hydrate: () => Promise<void>;
  login: (email: string, password: string) => Promise<AuthSessionDto>;
  register: (payload: RegistroRequest) => Promise<AuthSessionDto>;
  logout: () => Promise<void>;
  clearLocalSession: () => Promise<void>;
}

const secureTokenStorage: TokenStorage = {
  getItem: (key) => SecureStore.getItemAsync(key),
  setItem: (key, value) => SecureStore.setItemAsync(key, value),
  deleteItem: (key) => SecureStore.deleteItemAsync(key),
};

const defaultAuthApi: AuthApi = {
  login: (email, password) => loginApi({ email, password }),
  register: (payload) => registerApi(payload),
  me: (token) => fetchCurrentSession(token),
  logout: () => logoutApi(),
};

export function createAuthStore(
  storage: TokenStorage = secureTokenStorage,
  api: AuthApi = defaultAuthApi
): UseBoundStore<StoreApi<AuthState>> {
  return create<AuthState>((set) => ({
    status: 'loading',
    token: null,
    user: null,

    hydrate: async () => {
      try {
        const storedToken = await storage.getItem(AUTH_TOKEN_KEY);
        if (!storedToken) {
          set({ status: 'guest', token: null, user: null });
          return;
        }
        const session = await api.me(storedToken);
        set({ status: 'authenticated', token: storedToken, user: session });
      } catch {
        await storage.deleteItem(AUTH_TOKEN_KEY).catch(() => undefined);
        set({ status: 'guest', token: null, user: null });
      }
    },

    login: async (email, password) => {
      const auth = await api.login(email.trim(), password);
      await storage.setItem(AUTH_TOKEN_KEY, auth.token);
      let session: AuthSessionDto;
      try {
        session = await api.me(auth.token);
      } catch {
        session = {
          id: 0,
          nombre: auth.nombre,
          email: email.trim().toLowerCase(),
          rol: auth.rol,
          activo: true,
        };
      }
      set({ status: 'authenticated', token: auth.token, user: session });
      return session;
    },

    register: async (payload) => {
      const auth = await api.register(payload);
      await storage.setItem(AUTH_TOKEN_KEY, auth.token);
      let session: AuthSessionDto;
      try {
        session = await api.me(auth.token);
      } catch {
        session = {
          id: 0,
          nombre: auth.nombre,
          email: payload.email.trim().toLowerCase(),
          rol: auth.rol,
          activo: true,
        };
      }
      set({ status: 'authenticated', token: auth.token, user: session });
      return session;
    },

    logout: async () => {
      await api.logout().catch(() => undefined);
      await storage.deleteItem(AUTH_TOKEN_KEY).catch(() => undefined);
      set({ status: 'guest', token: null, user: null });
    },

    clearLocalSession: async () => {
      await storage.deleteItem(AUTH_TOKEN_KEY).catch(() => undefined);
      set({ status: 'guest', token: null, user: null });
    },
  }));
}

export const useAuthStore = createAuthStore();

export function bindAuthToApiClient(): void {
  configureApiClient({
    getToken: () => useAuthStore.getState().token,
    onUnauthorized: () => {
      if (useAuthStore.getState().token) {
        void useAuthStore.getState().clearLocalSession();
      }
    },
  });
}
