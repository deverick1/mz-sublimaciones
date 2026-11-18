package com.analista.mzsublimaciones;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit test verifying cart persistence avoids localStorage QuotaExceededError
 * when products or designs include oversized Base64 Data URLs.
 */
class CartStorageQuotaTest {

    @Test
    @DisplayName("Regresión Quota: Sanitiza Data URLs pesados al agregar producto al carrito")
    void shouldSanitizeOversizedDataUrlAndPersistCart_whenAddingProductWithHeavyPhoto() throws Exception {
        // ARRANGE
        Assumptions.assumeTrue(isNodeAvailable(), "Node.js no está disponible en PATH");
        String script = buildNodeHarnessScript("""
                const heavyPhoto = 'data:image/png;base64,' + 'A'.repeat(600000);
                window.mzCart.addToCart({
                  cartItemId: '10-1',
                  productId: 10,
                  nombre: 'Remera Sublimada',
                  precio: 15000,
                  icon: 'shirt',
                  foto: heavyPhoto,
                  cantidad: 1,
                  remera: true,
                  taza: false,
                  unidades: [{ archivoClave: null, archivoNombre: null, notas: '' }]
                });
                const persisted = JSON.parse(localStorage.getItem('mz_cart'));
                if (!Array.isArray(persisted) || persisted.length !== 1) {
                  throw new Error('Se esperaba 1 item persistido');
                }
                if (persisted[0].cartItemId !== '10-1') {
                  throw new Error('Se perdió cartItemId');
                }
                if (persisted[0].foto && persisted[0].foto.length > 1000) {
                  throw new Error('La foto Data URL pesada no fue saneada');
                }
                """);

        // ACT
        ProcessResult result = runNodeScript(script);

        // ASSERT
        assertEquals(0, result.exitCode(), "Fallo al persistir carrito con foto pesada:\n" + result.output());
    }

    @Test
    @DisplayName("Regresión Quota: Recupera escritura ante QuotaExceededError conservando metadata y archivoClave")
    void shouldRecoverFromQuotaExceeded_whenLegacyCartContainsHeavyPreviews() throws Exception {
        // ARRANGE
        Assumptions.assumeTrue(isNodeAvailable(), "Node.js no está disponible en PATH");
        String script = buildNodeHarnessScript("""
                const legacyCart = [{
                  cartItemId: 'legacy-1',
                  productId: 5,
                  nombre: 'Taza Mágica',
                  precio: 8000,
                  cantidad: 1,
                  foto: 'data:image/png;base64,' + 'B'.repeat(40000),
                  unidades: [{
                    archivoClave: 'disenos/abc.png',
                    archivoNombre: 'mi-foto.png',
                    preview: 'data:image/jpeg;base64,' + 'C'.repeat(220000),
                    notas: ''
                  }]
                }];
                localStorage.setItem('mz_cart', JSON.stringify(legacyCart));
                const reloaded = loadCartScripts();
                reloaded.window.mzCart.addToCart({
                  cartItemId: 'new-2',
                  productId: 6,
                  nombre: 'Gorra Trucker',
                  precio: 9500,
                  cantidad: 1,
                  foto: 'data:image/png;base64,' + 'D'.repeat(220000),
                  unidades: [{
                    archivoClave: 'disenos/def.png',
                    archivoNombre: 'logo.png',
                    preview: 'data:image/jpeg;base64,' + 'E'.repeat(220000),
                    notas: ''
                  }]
                });
                const persisted = JSON.parse(localStorage.getItem('mz_cart'));
                if (!Array.isArray(persisted) || persisted.length !== 2) {
                  throw new Error('Se esperaban 2 items persistidos tras recuperación');
                }
                if (persisted[0].unidades[0].archivoClave !== 'disenos/abc.png' ||
                    persisted[1].unidades[0].archivoClave !== 'disenos/def.png') {
                  throw new Error('Se perdieron archivoClave durante la recuperación');
                }
                """);

        // ACT
        ProcessResult result = runNodeScript(script);

        // ASSERT
        assertTrue(result.exitCode() == 0, "Fallo en recuperación de cuota:\n" + result.output());
    }

    private String buildNodeHarnessScript(String testBody) {
        String utilPath = Path.of("src/main/resources/static/js/core/utilidades.js").toAbsolutePath().toString().replace("\\", "/");
        String cartPath = Path.of("src/main/resources/static/js/modulos/carrito-estado.js").toAbsolutePath().toString().replace("\\", "/");
        return """
                const fs = require('fs');
                const vm = require('vm');
                const MAX_QUOTA_CHARS = 350000;
                const store = new Map();
                const localStorage = {
                  getItem: (k) => (store.has(k) ? store.get(k) : null),
                  setItem: (k, v) => {
                    const str = String(v);
                    if (str.length > MAX_QUOTA_CHARS) {
                      const err = new Error("Failed to execute 'setItem' on 'Storage': Setting the value of '" + k + "' exceeded the quota.");
                      err.name = 'QuotaExceededError';
                      throw err;
                    }
                    store.set(k, str);
                  },
                  removeItem: (k) => store.delete(k)
                };
                function loadCartScripts() {
                  const ctx = {
                    window: null,
                    document: { getElementById: () => null, querySelector: () => null, querySelectorAll: () => [], addEventListener: () => {} },
                    localStorage,
                    console,
                    setTimeout,
                    clearTimeout,
                    alert: () => {},
                    JSON, Number, String, Boolean, Array, Object, Error, Math, Date
                  };
                  ctx.window = ctx;
                  ctx.globalThis = ctx;
                  vm.createContext(ctx);
                  vm.runInContext(fs.readFileSync('%s', 'utf8'), ctx);
                  vm.runInContext(fs.readFileSync('%s', 'utf8'), ctx);
                  return ctx;
                }
                const initial = loadCartScripts();
                const window = initial.window;
                %s
                """.formatted(utilPath, cartPath, testBody);
    }

    private ProcessResult runNodeScript(String script) throws Exception {
        ProcessBuilder pb = new ProcessBuilder("node", "-");
        pb.redirectErrorStream(true);
        Process process = pb.start();
        try (OutputStream os = process.getOutputStream()) {
            os.write(script.getBytes(StandardCharsets.UTF_8));
        }
        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        int exitCode = process.waitFor();
        return new ProcessResult(exitCode, output);
    }

    private boolean isNodeAvailable() {
        try {
            Process process = new ProcessBuilder("node", "--version").start();
            return process.waitFor() == 0;
        } catch (Exception ignored) {
            return false;
        }
    }

    private record ProcessResult(int exitCode, String output) {
    }
}
