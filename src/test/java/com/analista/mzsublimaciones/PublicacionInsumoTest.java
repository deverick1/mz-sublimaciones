package com.analista.mzsublimaciones;

import com.analista.mzsublimaciones.Model.Producto;
import com.analista.mzsublimaciones.Repository.ProductoRepository;
import com.analista.mzsublimaciones.Service.InsumoService;
import com.analista.mzsublimaciones.Service.InsumoRequest;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Reglas de publicación en el catálogo público a partir de un producto.
 */
class PublicacionInsumoTest {

    private static final String NOMBRE = "Taza premium";

    private ProductoRepository productoRepository;
    private InsumoService insumoService;

    @BeforeEach
    void setUp() {
        productoRepository = mock(ProductoRepository.class);
        insumoService = new InsumoService(productoRepository);

        when(productoRepository.save(any(Producto.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(productoRepository.findById(anyInt()))
                .thenAnswer(invocation -> Optional.of(productoExistente()));
    }

    private Producto productoExistente() {
        Producto producto = new Producto();
        producto.setId(7);
        producto.setNombre(NOMBRE);
        producto.setStock(12);
        producto.setMinimo(3);
        producto.setUnidad("unidad");
        producto.setCategoria("Tazas");
        producto.setPrecio(1800.0);
        producto.setProveedor("Proveedor ABC");
        producto.setPublicado(true);
        return producto;
    }

    private InsumoRequest request(Boolean publicarEnTienda) {
        InsumoRequest request = new InsumoRequest();
        request.setNombre(NOMBRE);
        request.setCantidad(12);
        request.setMinimo(3);
        request.setUnidad("unidad");
        request.setCategoria("Tazas");
        request.setPrecio(1800.0);
        request.setProveedor("Proveedor ABC");
        request.setPublicarEnTienda(publicarEnTienda);
        return request;
    }

    private Producto productoGuardado() {
        ArgumentCaptor<Producto> captor = ArgumentCaptor.forClass(Producto.class);
        verify(productoRepository).save(captor.capture());
        return captor.getValue();
    }

    @Test
    @DisplayName("Un guardado sin publicarEnTienda no saca el producto de la tienda")
    void unGuardadoParcialNoDespublica() {
        insumoService.actualizarInsumo(7, request(null));

        assertTrue(productoGuardado().isPublicado(),
                "El producto ya estaba publicado y un guardado parcial no debe despublicarlo");
    }

    @Test
    @DisplayName("Un guardado sin publicarEnTienda actualiza los datos del producto publicado")
    void sinPedidoDePublicacionIgualSincronizaLosDatos() {
        InsumoRequest request = request(null);
        request.setPrecio(2500.0);

        insumoService.actualizarInsumo(7, request);

        Producto guardado = productoGuardado();
        assertTrue(guardado.isPublicado());
        assertEquals(2500.0, guardado.getPrecio(), "El precio tiene que reflejar el producto");
        assertEquals(12, guardado.getStock(), "El stock tiene que reflejar el producto");
    }

    @Test
    @DisplayName("publicarEnTienda en false saca el producto de la tienda")
    void sePuedeDespublicar() {
        insumoService.actualizarInsumo(7, request(false));

        assertFalse(productoGuardado().isPublicado());
    }

    @Test
    @DisplayName("publicarEnTienda en true publica, salvo que no quede stock")
    void noSePublicaSinStock() {
        when(productoRepository.findByNombreIgnoreCase(NOMBRE)).thenReturn(Optional.empty());

        InsumoRequest request = request(true);
        request.setCantidad(0);

        insumoService.guardarInsumo(request);

        assertFalse(productoGuardado().isPublicado(), "Sin stock no tiene sentido publicarlo");
    }
    @Test
    @DisplayName("Guardar insumo con fotos por variante crea las variantes en el producto")
    void guardarInsumoConFotosPorVarianteCreaVariantes() {
        when(productoRepository.findByNombreIgnoreCase(NOMBRE)).thenReturn(Optional.empty());

        InsumoRequest request = request(true);
        request.setFotosPorColor(Map.of(
                "BLANCO", "data:image/png;base64,blanco123",
                "NEGRO", "data:image/png;base64,negro123",
                "GRIS", "data:image/png;base64,gris123"
        ));

        insumoService.guardarInsumo(request);

        Producto guardado = productoGuardado();
        assertEquals(3, guardado.getVariantes().size());
        assertEquals("data:image/png;base64,blanco123", guardado.getFotosPorColor().get("BLANCO"));
        assertEquals("data:image/png;base64,negro123", guardado.getFotosPorColor().get("NEGRO"));
        assertEquals("data:image/png;base64,gris123", guardado.getFotosPorColor().get("GRIS"));
    }
}
