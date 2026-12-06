import AsyncStorage from '@react-native-async-storage/async-storage';
import { create, type StoreApi, type UseBoundStore } from 'zustand';
import { createJSONStorage, persist } from 'zustand/middleware';

import type {
  CategoriaProducto,
  CheckoutArchivoItem,
  TecnicaEstampado,
  TipoProducto,
} from '@/api/types';

export interface CartItem {
  cartItemId: string;
  productId: number;
  nombre: string;
  precioBase?: number;
  precio: number;
  precioMayorista: number | null;
  cantidadMinimaMayorista: number | null;
  cantidad: number;
  tipo: TipoProducto;
  categoriaComercial: CategoriaProducto;
  tecnica: TecnicaEstampado;
  tarifaEstampadoId: number | null;
  nombreEstampa?: string | null;
  medidaCm?: string | null;
  insumoBaseId: number | null;
  color: string | null;
  talle: string | null;
  foto: string | null;
  personalizable: boolean;
  sinEstampa: boolean;
  disponibleBajoProduccion: boolean;
  notas: string;
  archivos: CheckoutArchivoItem[];
}

export interface CartState {
  items: CartItem[];
  addItem: (item: CartItem) => void;
  upsertItem: (item: CartItem) => void;
  updateQuantity: (cartItemId: string, delta: number) => void;
  removeItem: (cartItemId: string) => void;
  clearCart: () => void;
  totalUnits: () => number;
}

function buildCartActions(
  set: StoreApi<CartState>['setState'],
  get: StoreApi<CartState>['getState']
): CartState {
  return {
    items: [],

    addItem: (item) => {
      set((state) => ({
        items: [...state.items, { ...item, cantidad: Math.max(1, Math.round(item.cantidad)) }],
      }));
    },

    upsertItem: (item) => {
      set((state) => {
        const exists = state.items.some((i) => i.cartItemId === item.cartItemId);
        const normalized = { ...item, cantidad: Math.max(1, Math.round(item.cantidad)) };
        return {
          items: exists
            ? state.items.map((i) => (i.cartItemId === item.cartItemId ? normalized : i))
            : [...state.items, normalized],
        };
      });
    },

    updateQuantity: (cartItemId, delta) => {
      set((state) => ({
        items: state.items.map((item) =>
          item.cartItemId === cartItemId
            ? { ...item, cantidad: Math.max(1, item.cantidad + delta) }
            : item
        ),
      }));
    },

    removeItem: (cartItemId) => {
      set((state) => ({
        items: state.items.filter((item) => item.cartItemId !== cartItemId),
      }));
    },

    clearCart: () => {
      set({ items: [] });
    },

    totalUnits: () => get().items.reduce((sum, item) => sum + item.cantidad, 0),
  };
}

export function createCartStore(): UseBoundStore<StoreApi<CartState>> {
  return create<CartState>((set, get) => buildCartActions(set, get));
}

export const useCartStore = create<CartState>()(
  persist((set, get) => buildCartActions(set, get), {
    name: 'mz_mobile_cart_v1',
    storage: createJSONStorage(() => AsyncStorage),
    partialize: (state) => ({ items: state.items }),
  })
);

export function createCartItemId(): string {
  return `mz-${Date.now()}-${Math.random().toString(36).slice(2, 8)}`;
}
