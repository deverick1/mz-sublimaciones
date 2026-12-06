package com.analista.mzsublimaciones;

import com.analista.mzsublimaciones.Model.Producto;
import com.analista.mzsublimaciones.Model.TipoProducto;
import com.analista.mzsublimaciones.Repository.ProductoRepository;
import com.analista.mzsublimaciones.Service.InsumoRequest;
import com.analista.mzsublimaciones.Service.InsumoService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit test suite for {@link InsumoService} publication and variant rules following ATDD and AAA pattern.
 * Covers Acceptance Criteria CA-03, CA-04 and Business Rules RN-02 to RN-04 of [STK-01].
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

    @Test
    @DisplayName("RN-03: Un guardado parcial sin publicarEnTienda conserva publicado el producto")
    void shouldKeepProductPublished_whenPartialUpdateHasNullPublishFlag() {
        // ARRANGE
        InsumoRequest request = crearRequest(null);

        // ACT
        insumoService.actualizarInsumo(7, request);

        // ASSERT
        ArgumentCaptor<Producto> captor = ArgumentCaptor.forClass(Producto.class);
        verify(productoRepository).save(captor.capture());
        assertTrue(captor.getValue().isPublicado());
    }

    @Test
    @DisplayName("RN-03: Un guardado sin publicarEnTienda actualiza los atributos del producto publicado")
    void shouldUpdateProductPriceAndKeepPublished_whenPublishFlagIsNull() {
        // ARRANGE
        InsumoRequest request = crearRequest(null);
        request.setPrecio(2500.0);

        // ACT
        insumoService.actualizarInsumo(7, request);

        // ASSERT
        ArgumentCaptor<Producto> captor = ArgumentCaptor.forClass(Producto.class);
        verify(productoRepository).save(captor.capture());
        Producto guardado = captor.getValue();
        assertTrue(guardado.isPublicado());
        assertEquals(2500.0, guardado.getPrecio());
        assertEquals(12, guardado.getStock());
    }

    @Test
    @DisplayName("RN-04: Enviar publicarEnTienda en false despublica el producto de la tienda")
    void shouldUnpublishProduct_whenPublishFlagIsFalse() {
        // ARRANGE
        InsumoRequest request = crearRequest(false);

        // ACT
        insumoService.actualizarInsumo(7, request);

        // ASSERT
        ArgumentCaptor<Producto> captor = ArgumentCaptor.forClass(Producto.class);
        verify(productoRepository).save(captor.capture());
        assertFalse(captor.getValue().isPublicado());
    }

    @Test
    @DisplayName("RN-02: Impide publicar un producto cuando su stock es cero incluso con publicarEnTienda en true")
    void shouldNotPublishProduct_whenStockIsZeroDespitePublishFlagTrue() {
        // ARRANGE
        when(productoRepository.findByNombreIgnoreCase(NOMBRE)).thenReturn(Optional.empty());
        InsumoRequest request = crearRequest(true);
        request.setCantidad(0);

        // ACT
        insumoService.guardarInsumo(request);

        // ASSERT
        ArgumentCaptor<Producto> captor = ArgumentCaptor.forClass(Producto.class);
        verify(productoRepository).save(captor.capture());
        assertFalse(captor.getValue().isPublicado());
    }

    @Test
    @DisplayName("CA-03: Guardar insumo con fotos por color crea las variantes correspondientes en el producto")
    void shouldCreateColorVariants_whenPhotosByColorAreProvided() {
        // ARRANGE
        when(productoRepository.findByNombreIgnoreCase(NOMBRE)).thenReturn(Optional.empty());
        InsumoRequest request = crearRequest(true);
        request.setFotosPorColor(Map.of(
                "BLANCO", "data:image/png;base64,blanco123",
                "NEGRO", "data:image/png;base64,negro123",
                "GRIS", "data:image/png;base64,gris123"
        ));

        // ACT
        insumoService.guardarInsumo(request);

        // ASSERT
        ArgumentCaptor<Producto> captor = ArgumentCaptor.forClass(Producto.class);
        verify(productoRepository).save(captor.capture());
        Producto guardado = captor.getValue();
        assertEquals(3, guardado.getVariantes().size());
        assertEquals("data:image/png;base64,blanco123", guardado.getFotosPorColor().get("BLANCO"));
        assertEquals("data:image/png;base64,negro123", guardado.getFotosPorColor().get("NEGRO"));
        assertEquals("data:image/png;base64,gris123", guardado.getFotosPorColor().get("GRIS"));
    }

    @Test
    @DisplayName("DEL-01: Elimina físicamente el producto cuando no tiene pedidos ni ítems asociados")
    void shouldDeletePhysically_whenProductHasNoAssociatedOrders() {
        // ARRANGE
        when(productoRepository.countPedidosAsociados(7)).thenReturn(0L);
        when(productoRepository.countItemsPedidoAsociados(7)).thenReturn(0L);

        // ACT
        String res = insumoService.eliminarInsumo(7);

        // ASSERT
        assertEquals("Insumo eliminado correctamente", res);
        verify(productoRepository).delete(any(Producto.class));
        verify(productoRepository, never()).save(any(Producto.class));
    }

    @Test
    @DisplayName("DEL-02: Realiza baja lógica cuando el producto ya figura en historial de pedidos o ítems")
    void shouldArchiveSoftly_whenProductHasAssociatedOrdersOrItems() {
        // ARRANGE
        when(productoRepository.countPedidosAsociados(7)).thenReturn(0L);
        when(productoRepository.countItemsPedidoAsociados(7)).thenReturn(2L);

        // ACT
        String res = insumoService.eliminarInsumo(7);

        // ASSERT
        assertEquals("Insumo archivado correctamente (conservado por historial de pedidos)", res);
        ArgumentCaptor<Producto> captor = ArgumentCaptor.forClass(Producto.class);
        verify(productoRepository).save(captor.capture());
        assertFalse(captor.getValue().isActivo());
        assertFalse(captor.getValue().isPublicado());
        verify(productoRepository, never()).delete(any(Producto.class));
    }

    @Test
    @DisplayName("DEL-03: Lista únicamente productos activos en listarInsumos")
    void shouldListOnlyActiveProducts_whenListarInsumosIsCalled() {
        // ARRANGE
        Producto activo = productoExistente();
        when(productoRepository.findByActivoTrueOrderByNombreAsc()).thenReturn(List.of(activo));

        // ACT
        List<Producto> resultado = insumoService.listarInsumos();

        // ASSERT
        assertEquals(1, resultado.size());
        verify(productoRepository).findByActivoTrueOrderByNombreAsc();
        verify(productoRepository, never()).findAll();
    }

    @Test
    @DisplayName("DEL-04: listarInsumos excluye DIGITAL_PACK para no mezclar Packs PDFs con productos físicos")
    void shouldExcludeDigitalPacksFromPhysicalInsumosList_whenListarInsumosIsCalled() {
        // ARRANGE
        Producto remera = productoExistente();
        remera.setTipo(TipoProducto.FISICO_PERSONALIZADO);

        Producto packPdf = new Producto();
        packPdf.setId(99);
        packPdf.setNombre("Mega Pack Escolar PDF");
        packPdf.setTipo(TipoProducto.DIGITAL_PACK);
        packPdf.setActivo(true);

        when(productoRepository.findByActivoTrueOrderByNombreAsc()).thenReturn(List.of(remera, packPdf));

        // ACT
        List<Producto> resultado = insumoService.listarInsumos();

        // ASSERT
        assertEquals(1, resultado.size());
        assertEquals(7, resultado.get(0).getId());
        verify(productoRepository).findByActivoTrueOrderByNombreAsc();
    }

    @Test
    @DisplayName("Mayorista Individual: Limpiar precio mayorista al editar deja precioMayorista y cantidadMinimaMayorista en null")
    void shouldClearWholesaleConfig_whenLimpiarPrecioMayoristaIsTrueOrZeroOnUpdate() {
        // ARRANGE
        Producto existente = productoExistente();
        existente.setPrecio(10000.0);
        existente.setPrecioFijo(new BigDecimal("10000.00"));
        existente.setPrecioMayorista(8000.0);
        existente.setCantidadMinimaMayorista(6);
        when(productoRepository.findById(7)).thenReturn(Optional.of(existente));

        InsumoRequest reqLimpiar = crearRequest(true);
        reqLimpiar.setPrecio(10000.0);
        reqLimpiar.setPrecioMayorista(null);
        reqLimpiar.setCantidadMinimaMayorista(null);
        reqLimpiar.setLimpiarPrecioMayorista(true);

        // ACT
        Producto actualizado = insumoService.actualizarInsumo(7, reqLimpiar);

        // ASSERT
        assertNull(actualizado.getPrecioMayorista());
        assertNull(actualizado.getCantidadMinimaMayorista());
    }

    @Test
    @DisplayName("Mayorista Individual: Actualización parcial conserva mayorista y editar precio sincroniza precioFijo")
    void shouldPreserveWholesaleOnPartialUpdateAndSyncPrecioFijo_whenPriceUpdated() {
        // ARRANGE
        Producto existente = productoExistente();
        existente.setPrecio(10000.0);
        existente.setPrecioFijo(new BigDecimal("10000.00"));
        existente.setPrecioMayorista(8000.0);
        existente.setCantidadMinimaMayorista(6);
        when(productoRepository.findById(7)).thenReturn(Optional.of(existente));

        InsumoRequest partial = crearRequest(null);
        partial.setPrecio(12000.0);
        partial.setPrecioMayorista(null);
        partial.setCantidadMinimaMayorista(null);
        partial.setLimpiarPrecioMayorista(null);

        // ACT
        Producto actualizado = insumoService.actualizarInsumo(7, partial);

        // ASSERT
        assertEquals(12000.0, actualizado.getPrecio());
        assertEquals(new BigDecimal("12000.00"), actualizado.getPrecioFijo());
        assertEquals(8000.0, actualizado.getPrecioMayorista());
        assertEquals(6, actualizado.getCantidadMinimaMayorista());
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

    private InsumoRequest crearRequest(Boolean publicarEnTienda) {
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
}
