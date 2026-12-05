import { File, Paths } from 'expo-file-system';
import * as Sharing from 'expo-sharing';

import type { ClienteDescargaDto } from '@/api/types';
import { buildProtectedDownloadRequest } from '@/features/perfil/perfilLogic';

export async function descargarYCompartirPack(
  descarga: ClienteDescargaDto,
  token: string | null,
  onProgress?: (percent: number) => void
): Promise<string> {
  const req = buildProtectedDownloadRequest(descarga, token);
  const destination = new File(Paths.cache, req.fileName);

  const downloaded = await File.downloadFileAsync(req.url, destination, {
    headers: req.headers,
    idempotent: true,
    onProgress: (progress) => {
      if (onProgress && progress.totalBytes > 0) {
        const pct = Math.min(100, Math.round((progress.bytesWritten / progress.totalBytes) * 100));
        onProgress(pct);
      }
    },
  });

  const canShare = await Sharing.isAvailableAsync();
  if (canShare) {
    await Sharing.shareAsync(downloaded.uri, {
      dialogTitle: descarga.nombrePack,
    });
  }

  return downloaded.uri;
}
