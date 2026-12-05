import { File as ExpoFile } from 'expo-file-system';

import { apiRequest } from '@/api/client';
import type { CaraDiseno } from '@/api/types';

export const MAX_DESIGN_BYTES = 10 * 1024 * 1024; // 10 MB (alineado a DisenoClienteService.MAX_BYTES_DISENO)

export interface LocalDesignFile {
  uri: string;
  fileName?: string | null;
  mimeType?: string | null;
  fileSize?: number | null;
}

export interface DisenoClienteUploadResponse {
  storageKey: string;
  clave: string;
  cara: CaraDiseno;
  nombreOriginal: string;
  nombre: string;
  contentType: string;
  tamanoBytes: number;
}

export interface DisenoDobleCaraResponse {
  frente: DisenoClienteUploadResponse;
  espalda: DisenoClienteUploadResponse;
}

const ALLOWED_MIME_TYPES = new Set(['image/png', 'image/jpeg', 'image/jpg']);

function inferMimeType(file: LocalDesignFile): string {
  const mime = (file.mimeType ?? '').trim().toLowerCase();
  if (mime) {
    return mime === 'image/jpg' ? 'image/jpeg' : mime;
  }
  const source = (file.fileName || file.uri || '').toLowerCase();
  if (source.endsWith('.png')) return 'image/png';
  if (source.endsWith('.jpg') || source.endsWith('.jpeg')) return 'image/jpeg';
  return '';
}

export function validarArchivoDisenoLocal(file: LocalDesignFile): {
  uri: string;
  name: string;
  type: string;
} {
  if (!file?.uri) {
    throw new Error('Seleccioná un archivo de imagen válido.');
  }
  if (typeof file.fileSize === 'number' && file.fileSize > MAX_DESIGN_BYTES) {
    throw new Error('Cada diseño debe pesar como máximo 10 MB.');
  }

  const mime = inferMimeType(file);
  if (!ALLOWED_MIME_TYPES.has(mime)) {
    throw new Error('El diseño debe ser una imagen PNG o JPEG válida.');
  }

  const ext = mime === 'image/png' ? '.png' : '.jpg';
  const rawName = (file.fileName ?? '').trim();
  const safeName = rawName
    ? rawName.replace(/[^A-Za-z0-9._-]/g, '_')
    : `diseno-${Date.now()}${ext}`;

  return {
    uri: file.uri,
    name: safeName,
    type: mime,
  };
}

export interface ExpoFormDataFilePart {
  name: string;
  type: string;
  bytes: () => Promise<Uint8Array>;
}

/**
 * Construye una parte compatible con Expo Winter Fetch (`convertFormDataAsync`),
 * que en Expo SDK 58 exige `Blob` o un objeto con método `.bytes()` (no el antiguo `{ uri }`).
 */
export function buildExpoFormDataFilePart(file: {
  uri: string;
  name: string;
  type: string;
}): ExpoFormDataFilePart {
  const nativeFile = new ExpoFile(file.uri);
  return {
    name: file.name,
    type: file.type,
    bytes: () => nativeFile.bytes(),
  };
}

function appendNativeFile(
  formData: FormData,
  field: string,
  file: { uri: string; name: string; type: string }
) {
  const part = buildExpoFormDataFilePart(file);
  formData.append(field, part as unknown as Blob);
}

export async function subirDisenoSimple(
  file: LocalDesignFile,
  cara: CaraDiseno = 'UNICA'
): Promise<DisenoClienteUploadResponse> {
  const normalized = validarArchivoDisenoLocal(file);
  const formData = new FormData();
  appendNativeFile(formData, 'file', normalized);

  return apiRequest<DisenoClienteUploadResponse>(
    `/api/publico/disenos/upload?cara=${encodeURIComponent(cara)}`,
    {
      method: 'POST',
      body: formData,
      skipAuth: true,
    }
  );
}

export async function subirDisenoDobleCara(
  frente: LocalDesignFile,
  espalda: LocalDesignFile
): Promise<DisenoDobleCaraResponse> {
  const normFrente = validarArchivoDisenoLocal(frente);
  const normEspalda = validarArchivoDisenoLocal(espalda);
  const formData = new FormData();
  appendNativeFile(formData, 'frente', normFrente);
  appendNativeFile(formData, 'espalda', normEspalda);

  return apiRequest<DisenoDobleCaraResponse>('/api/publico/disenos/upload-doble-cara', {
    method: 'POST',
    body: formData,
    skipAuth: true,
  });
}
