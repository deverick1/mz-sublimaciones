package com.analista.mzsublimaciones;

import com.analista.mzsublimaciones.Model.Producto;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ProductoPrecioTest {

    @Test
    void getPrecioEfectivoAplicaPrecioMinoristaSiNoAlcanzaMinimo() {
        Producto producto = new Producto();
        producto.setPrecio(5000.0);
        producto.setPrecioMayorista(4000.0);
        producto.setCantidadMinimaMayorista(10);

        assertEquals(5000.0, producto.getPrecioEfectivo(1));
        assertEquals(5000.0, producto.getPrecioEfectivo(9));
    }

    @Test
    void getPrecioEfectivoAplicaPrecioMayoristaSiAlcanzaOSuperaMinimo() {
        Producto producto = new Producto();
        producto.setPrecio(5000.0);
        producto.setPrecioMayorista(4000.0);
        producto.setCantidadMinimaMayorista(10);

        assertEquals(4000.0, producto.getPrecioEfectivo(10));
        assertEquals(4000.0, producto.getPrecioEfectivo(25));
    }

    @Test
    void getPrecioEfectivoMantienePrecioMinoristaSiNoHayPrecioMayoristaConfigurado() {
        Producto producto = new Producto();
        producto.setPrecio(5000.0);
        producto.setPrecioMayorista(null);
        producto.setCantidadMinimaMayorista(10);

        assertEquals(5000.0, producto.getPrecioEfectivo(50));

        producto.setPrecioMayorista(0.0);
        assertEquals(5000.0, producto.getPrecioEfectivo(50));
    }
}
