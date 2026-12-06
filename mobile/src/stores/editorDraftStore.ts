import { create } from 'zustand';

import type {
  CategoriaProducto,
  CheckoutArchivoItem,
  TecnicaEstampado,
  TipoProducto,
} from '@/api/types';

export interface EditorDraft {
  cartItemId: string;
  isEditingCartItem: boolean;
  productId: number;
  nombre: string;
  precioBase: number;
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
  remera: boolean;
  taza: boolean;
  disponibleBajoProduccion: boolean;
  notas: string;
  archivosExistentes: CheckoutArchivoItem[];
}

interface EditorDraftState {
  draft: EditorDraft | null;
  setDraft: (draft: EditorDraft) => void;
  clearDraft: () => void;
}

export const useEditorDraftStore = create<EditorDraftState>((set) => ({
  draft: null,
  setDraft: (draft) => set({ draft }),
  clearDraft: () => set({ draft: null }),
}));
