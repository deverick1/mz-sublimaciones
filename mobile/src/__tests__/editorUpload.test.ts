import { configureApiClient } from '@/api/client';
import {
  buildExpoFormDataFilePart,
  MAX_DESIGN_BYTES,
  subirDisenoDobleCara,
  subirDisenoSimple,
  validarArchivoDisenoLocal,
} from '@/features/editor/uploadService';

describe('Editor Upload Service (Fase 3)', () => {
  const originalFetch = globalThis.fetch;

  beforeEach(() => {
    configureApiClient({
      baseUrl: 'http://192.168.1.20:8080',
      getToken: () => null,
    });
  });

  afterEach(() => {
    globalThis.fetch = originalFetch;
    jest.restoreAllMocks();
  });

  test('shouldRejectOversizedFile_whenFileExceeds10MbLimit', () => {
    // ARRANGE
    const oversized = {
      uri: 'file:///photo.png',
      fileName: 'huge.png',
      mimeType: 'image/png',
      fileSize: MAX_DESIGN_BYTES + 1,
    };

    // ACT & ASSERT
    expect(() => validarArchivoDisenoLocal(oversized)).toThrow('10 MB');
  });

  test('shouldRejectUnsupportedFormat_whenFileIsHeicOrWebp', () => {
    // ARRANGE
    const heic = {
      uri: 'file:///IMG_001.HEIC',
      fileName: 'IMG_001.HEIC',
      mimeType: 'image/heic',
      fileSize: 500_000,
    };

    // ACT & ASSERT
    expect(() => validarArchivoDisenoLocal(heic)).toThrow('PNG o JPEG');
  });

  test('shouldBuildExpoSdk58FileBlobPartWithoutLegacyUri_whenPreparingMultipartUpload', async () => {
    // ARRANGE
    const normalized = validarArchivoDisenoLocal({
      uri: 'file:///var/mobile/Containers/logo.png',
      fileName: 'mi logo.png',
      mimeType: 'image/png',
      fileSize: 120_000,
    });

    // ACT
    const part = buildExpoFormDataFilePart(normalized);
    const bytes = await part.bytes();

    // ASSERT
    expect(part.name).toBe('mi_logo.png');
    expect(part.type).toBe('image/png');
    expect('uri' in part).toBe(false);
    expect(bytes).toBeInstanceOf(Uint8Array);
    expect(bytes.length).toBeGreaterThan(0);
  });

  test('shouldUploadSingleFaceMultipart_whenValidPngFileIsProvided', async () => {
    // ARRANGE
    const fetchMock = jest.fn().mockResolvedValue({
      ok: true,
      status: 200,
      headers: new Headers({ 'content-type': 'application/json' }),
      json: async () => ({
        storageKey: 'private/disenos-clientes/abc-logo.png',
        clave: 'private/disenos-clientes/abc-logo.png',
        cara: 'FRENTE',
        nombreOriginal: 'logo.png',
        nombre: 'logo.png',
        contentType: 'image/png',
        tamanoBytes: 120_000,
      }),
    });
    globalThis.fetch = fetchMock as unknown as typeof fetch;

    // ACT
    const res = await subirDisenoSimple(
      {
        uri: 'file:///logo.png',
        fileName: 'logo.png',
        mimeType: 'image/png',
        fileSize: 120_000,
      },
      'FRENTE'
    );

    // ASSERT
    expect(res.storageKey).toBe('private/disenos-clientes/abc-logo.png');
    expect(fetchMock).toHaveBeenCalledWith(
      'http://192.168.1.20:8080/api/publico/disenos/upload?cara=FRENTE',
      expect.objectContaining({ method: 'POST', body: expect.any(FormData) })
    );
  });

  test('shouldUploadDoubleFaceMultipart_whenBothFrenteAndEspaldaAreProvided', async () => {
    // ARRANGE
    const fetchMock = jest.fn().mockResolvedValue({
      ok: true,
      status: 200,
      headers: new Headers({ 'content-type': 'application/json' }),
      json: async () => ({
        frente: {
          storageKey: 'private/disenos-clientes/frente.png',
          clave: 'private/disenos-clientes/frente.png',
          cara: 'FRENTE',
          nombreOriginal: 'frente.png',
          nombre: 'frente.png',
          contentType: 'image/png',
          tamanoBytes: 90_000,
        },
        espalda: {
          storageKey: 'private/disenos-clientes/espalda.jpg',
          clave: 'private/disenos-clientes/espalda.jpg',
          cara: 'ESPALDA',
          nombreOriginal: 'espalda.jpg',
          nombre: 'espalda.jpg',
          contentType: 'image/jpeg',
          tamanoBytes: 110_000,
        },
      }),
    });
    globalThis.fetch = fetchMock as unknown as typeof fetch;

    // ACT
    const res = await subirDisenoDobleCara(
      { uri: 'file:///frente.png', fileName: 'frente.png', mimeType: 'image/png', fileSize: 90_000 },
      { uri: 'file:///espalda.jpg', fileName: 'espalda.jpg', mimeType: 'image/jpeg', fileSize: 110_000 }
    );

    // ASSERT
    expect(res.frente.storageKey).toBe('private/disenos-clientes/frente.png');
    expect(res.espalda.storageKey).toBe('private/disenos-clientes/espalda.jpg');
    expect(fetchMock).toHaveBeenCalledWith(
      'http://192.168.1.20:8080/api/publico/disenos/upload-doble-cara',
      expect.objectContaining({ method: 'POST', body: expect.any(FormData) })
    );
  });
});
