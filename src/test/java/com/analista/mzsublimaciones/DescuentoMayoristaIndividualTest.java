package com.analista.mzsublimaciones;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * Automated JS & template verification suite for individual per-product wholesale discount logic
 * (StockAdmin validation, carrito-estado effective pricing without global 10-unit pooling,
 * and removal of legacy hardcoded 10+ copy) following AAA pattern.
 */
class DescuentoMayoristaIndividualTest {

    @Test
    @DisplayName("StockAdmin JS: validarDescuentoMayorista valida mínimo propio, limpia vacíos y rechaza inválidos")
    void shouldValidatePerProductWholesaleInStockAdmin_whenCreatingOrClearingDiscount() throws Exception {
        // ARRANGE
        Assumptions.assumeTrue(isNodeAvailable(), "Node.js no está disponible en PATH");
        String stockPath = Path.of("src/main/resources/static/js/stock.js").toAbsolutePath().toString().replace("\\", "/");
        String script = """
                const assert = require('assert');
                const StockAdmin = require('%s');

                // Ambos vacíos -> limpia el descuento mayorista
                const cleared = StockAdmin.validarDescuentoMayorista(10000, '', '');
                assert.strictEqual(cleared.ok, true);
                assert.strictEqual(cleared.precioMayorista, null);
                assert.strictEqual(cleared.cantidadMinimaMayorista, null);
                assert.strictEqual(cleared.limpiarPrecioMayorista, true);

                // Configuración válida con mínimo propio distinto de 10 (ej: 6)
                const valid = StockAdmin.validarDescuentoMayorista(6500, '5000', '6');
                assert.strictEqual(valid.ok, true);
                assert.strictEqual(valid.precioMayorista, 5000);
                assert.strictEqual(valid.cantidadMinimaMayorista, 6);
                assert.strictEqual(valid.limpiarPrecioMayorista, false);

                // Mayorista >= minorista rechazado
                const invalidPrice = StockAdmin.validarDescuentoMayorista(10000, '10000', '6');
                assert.strictEqual(invalidPrice.ok, false);
                assert.strictEqual(invalidPrice.field, 'precioMayorista');

                // Falta cantidad mínima cuando se carga precio mayorista
                const missingMin = StockAdmin.validarDescuentoMayorista(10000, '8000', '');
                assert.strictEqual(missingMin.ok, false);
                assert.strictEqual(missingMin.field, 'cantidadMinimaMayorista');

                // Mínimo < 1 rechazado
                const zeroMin = StockAdmin.validarDescuentoMayorista(10000, '8000', '0');
                assert.strictEqual(zeroMin.ok, false);
                assert.strictEqual(zeroMin.field, 'cantidadMinimaMayorista');

                // Mínimo sin precio mayorista rechazado
                const orphanMin = StockAdmin.validarDescuentoMayorista(10000, '', '5');
                assert.strictEqual(orphanMin.ok, false);
                assert.strictEqual(orphanMin.field, 'precioMayorista');
                """.formatted(stockPath);

        // ACT
        ProcessResult result = runNodeScript(script);

        // ASSERT
        assertEquals(0, result.exitCode(), "Fallo en StockAdmin.validarDescuentoMayorista:\n" + result.output());
    }

    @Test
    @DisplayName("Carrito JS: Acumula mismo producto en distinto talle/color y NO mezcla productos distintos")
    void shouldAccumulatePerProductWithoutMixingDistinctProducts_whenComputingEffectiveUnitPrice() throws Exception {
        // ARRANGE
        Assumptions.assumeTrue(isNodeAvailable(), "Node.js no está disponible en PATH");
        String utilPath = Path.of("src/main/resources/static/js/core/utilidades.js").toAbsolutePath().toString().replace("\\", "/");
        String cartPath = Path.of("src/main/resources/static/js/modulos/carrito-estado.js").toAbsolutePath().toString().replace("\\", "/");

        String script = """
                const assert = require('assert');
                const fs = require('fs');
                const vm = require('vm');
                const store = new Map();
                const localStorage = {
                  getItem: (k) => (store.has(k) ? store.get(k) : null),
                  setItem: (k, v) => store.set(k, String(v)),
                  removeItem: (k) => store.delete(k)
                };
                const ctx = {
                  window: null,
                  document: { getElementById: () => null, querySelector: () => null, querySelectorAll: () => [], body: { classList: { contains: () => false } }, addEventListener: () => {} },
                  localStorage,
                  console,
                  setTimeout,
                  clearTimeout,
                  JSON, Number, String, Boolean, Array, Object, Error, Math, Date
                };
                ctx.window = ctx;
                ctx.globalThis = ctx;
                vm.createContext(ctx);
                vm.runInContext(fs.readFileSync('%s', 'utf8'), ctx);
                vm.runInContext(fs.readFileSync('%s', 'utf8'), ctx);

                const getEffective = ctx.window.mzCart.getEffectiveUnitPrice;

                // 1) 5 unidades de producto 1 (min 10) + 5 unidades de producto 2 (min 10) = 10 físicos totales,
                // ninguno alcanza su mínimo individual -> ambos permanecen a precio minorista.
                const mixedBelow = [
                  { productId: 1, precioBase: 10000, precio: 10000, precioListaUnitario: 10000, precioMayorista: 8000, cantidadMinimaMayorista: 10, cantidad: 5, tipo: 'FISICO_LISO' },
                  { productId: 2, precioBase: 6500, precio: 6500, precioListaUnitario: 6500, precioMayorista: 5000, cantidadMinimaMayorista: 10, cantidad: 5, tipo: 'FISICO_LISO' }
                ];
                assert.strictEqual(getEffective(mixedBelow[0], mixedBelow), 10000);
                assert.strictEqual(getEffective(mixedBelow[1], mixedBelow), 6500);

                // 2) Mismo producto 10 personalizado en talle M Blanco (3 u.) y talle L Negro (2 u.) con mínimo 5:
                // acumula 5 unidades y baja SOLO el precio base ($10.000 -> $8.000), manteniendo fija la estampa ($5.000 y $6.000).
                const sameProductPersonalized = [
                  { productId: 10, precioBase: 10000, precio: 15000, precioListaUnitario: 15000, precioMayorista: 8000, cantidadMinimaMayorista: 5, cantidad: 3, tipo: 'FISICO_PERSONALIZADO' },
                  { productId: 10, precioBase: 10000, precio: 16000, precioListaUnitario: 16000, precioMayorista: 8000, cantidadMinimaMayorista: 5, cantidad: 2, tipo: 'FISICO_PERSONALIZADO' }
                ];
                assert.strictEqual(getEffective(sameProductPersonalized[0], sameProductPersonalized), 13000);
                assert.strictEqual(getEffective(sameProductPersonalized[1], sameProductPersonalized), 14000);

                // 3) DIGITAL_PACK nunca recibe descuento mayorista aunque alcance el mínimo.
                const digitalPack = [
                  { productId: 99, precioBase: 4500, precio: 4500, precioListaUnitario: 4500, precioMayorista: 3000, cantidadMinimaMayorista: 5, cantidad: 10, tipo: 'DIGITAL_PACK' }
                ];
                assert.strictEqual(getEffective(digitalPack[0], digitalPack), 4500);
                """.formatted(utilPath, cartPath);

        // ACT
        ProcessResult result = runNodeScript(script);

        // ASSERT
        assertEquals(0, result.exitCode(), "Fallo en getEffectiveUnitPrice:\n" + result.output());
    }

    @Test
    @DisplayName("Templates y UI: No existen textos hardcodeados con la regla global de 10 productos")
    void shouldNotContainHardcodedTenUnitGlobalDiscountCopy_inStorefrontAndMobileViews() throws Exception {
        // ARRANGE
        String detalleJs = Files.readString(Path.of("src/main/resources/static/js/modulos/detalle-producto.js"), StandardCharsets.UTF_8);
        String inicioHtml = Files.readString(Path.of("src/main/resources/templates/tienda/inicio.html"), StandardCharsets.UTF_8);
        String modalDetalleHtml = Files.readString(Path.of("src/main/resources/templates/componentes/modal-detalle-producto.html"), StandardCharsets.UTF_8);
        String mobileDetalleTsx = Files.readString(Path.of("mobile/src/app/producto/[id].tsx"), StandardCharsets.UTF_8);

        // ACT & ASSERT
        assertFalse(detalleJs.contains("10+ físicos"), "detalle-producto.js no debe hardcodear 10+ físicos");
        assertFalse(inicioHtml.contains("Al sumar 10 o más unidades"), "inicio.html no debe hardcodear regla global de 10+");
        assertFalse(modalDetalleHtml.contains("acumula descuentos por cantidad"), "modal-detalle-producto.html no debe anunciar acumulación global por técnica");
        assertFalse(mobileDetalleTsx.contains("llevando 10 o más"), "mobile/src/app/producto/[id].tsx no debe hardcodear llevando 10 o más");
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
