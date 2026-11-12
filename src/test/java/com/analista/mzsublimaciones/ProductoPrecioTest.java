package com.analista.mzsublimaciones;

import com.analista.mzsublimaciones.Model.Producto;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Unit test suite for {@link Producto#getPrecioEfectivo(int)} following ATDD and AAA pattern.
 * Covers Acceptance Criteria CA-01 to CA-03 and Business Rule RN-01 of [WEB-01].
 */
class ProductoPrecioTest {

    @ParameterizedTest(name = "CA-01: Cantidad {0} (< 10) aplica precio minorista 5000.0")
    @ValueSource(ints = {1, 5, 9})
    @DisplayName("CA-01/RN-01: Aplica precio minorista cuando la cantidad es inferior al mínimo mayorista")
    void shouldReturnRetailPrice_whenQuantityIsBelowWholesaleMinimum(int quantity) {
        // ARRANGE
        Producto producto = crearProductoConMayorista(5000.0, 4000.0, 10);

        // ACT
        double effectivePrice = producto.getPrecioEfectivo(quantity);

        // ASSERT
        assertEquals(5000.0, effectivePrice);
    }

    @ParameterizedTest(name = "CA-02: Cantidad {0} (>= 10) aplica precio mayorista 4000.0")
    @ValueSource(ints = {10, 25, 50})
    @DisplayName("CA-02/RN-01: Aplica precio mayorista cuando la cantidad alcanza o supera el mínimo")
    void shouldReturnWholesalePrice_whenQuantityMeetsOrExceedsMinimum(int quantity) {
        // ARRANGE
        Producto producto = crearProductoConMayorista(5000.0, 4000.0, 10);

        // ACT
        double effectivePrice = producto.getPrecioEfectivo(quantity);

        // ASSERT
        assertEquals(4000.0, effectivePrice);
    }

    @ParameterizedTest(name = "CA-03: Precio mayorista inválido {0} mantiene precio minorista 5000.0")
    @NullSource
    @ValueSource(doubles = {0.0, -500.0})
    @DisplayName("CA-03/RN-01: Mantiene precio minorista cuando el precio mayorista es nulo o no positivo")
    void shouldReturnRetailPrice_whenWholesalePriceIsNullOrNonPositive(Double invalidWholesalePrice) {
        // ARRANGE
        Producto producto = crearProductoConMayorista(5000.0, invalidWholesalePrice, 10);

        // ACT
        double effectivePrice = producto.getPrecioEfectivo(50);

        // ASSERT
        assertEquals(5000.0, effectivePrice);
    }

    private Producto crearProductoConMayorista(double precio, Double precioMayorista, Integer minimoMayorista) {
        Producto producto = new Producto();
        producto.setPrecio(precio);
        producto.setPrecioMayorista(precioMayorista);
        producto.setCantidadMinimaMayorista(minimoMayorista);
        return producto;
    }
}
