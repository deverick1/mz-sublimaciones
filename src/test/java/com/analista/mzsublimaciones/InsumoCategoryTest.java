package com.analista.mzsublimaciones;

import com.analista.mzsublimaciones.Model.CategoriaProducto;
import com.analista.mzsublimaciones.Model.Producto;
import com.analista.mzsublimaciones.Model.TipoProducto;
import com.analista.mzsublimaciones.Repository.ProductoRepository;
import com.analista.mzsublimaciones.Service.InsumoRequest;
import com.analista.mzsublimaciones.Service.InsumoService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit test suite for {@link InsumoService} categories, tags and defaults following ATDD and AAA pattern.
 * Covers Acceptance Criteria CA-01, CA-02, CA-04 and Business Rule RN-01 of [STK-01].
 */
class InsumoCategoryTest {

    private ProductoRepository productoRepository;
    private InsumoService insumoService;

    @BeforeEach
    void setUp() {
        productoRepository = mock(ProductoRepository.class);
        insumoService = new InsumoService(productoRepository);
    }

    @Test
    @DisplayName("CA-01: Almacena correctamente la categoría asignada al producto")
    void shouldStoreCategory_whenSetOnProduct() {
        // ARRANGE
        Producto producto = new Producto();

        // ACT
        producto.setCategoria("Sublimación");

        // ASSERT
        assertEquals("Sublimación", producto.getCategoria());
    }

    @Test
    @DisplayName("CA-01: Inicializa los productos nuevos como publicados y con fecha de creación")
    void shouldSetPublishedTrueAndCreationDate_whenNewProductIsInstantiated() {
        // ARRANGE & ACT
        Producto producto = new Producto();

        // ASSERT
        assertTrue(producto.isPublicado());
        assertNotNull(producto.getFechaCreacion());
    }

    @Test
    @DisplayName("CA-01/CA-04: Publica el producto en el catálogo cuando se activa publicarEnTienda con stock positivo")
    void shouldSaveAndPublishProduct_whenPublishInStoreIsTrueAndStockIsPositive() {
        // ARRANGE
        InsumoRequest request = new InsumoRequest();
        request.setNombre("Taza premium");
        request.setCantidad(12);
        request.setMinimo(3);
        request.setUnidad("unidad");
        request.setCategoria("Tazas");
        request.setPrecio(1800.0);
        request.setProveedor("Proveedor ABC");
        request.setPublicarEnTienda(true);

        when(productoRepository.findByNombreIgnoreCase("Taza premium")).thenReturn(Optional.empty());
        when(productoRepository.save(any(Producto.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // ACT
        Producto guardado = insumoService.guardarInsumo(request);

        // ASSERT
        assertEquals("Taza premium", guardado.getNombre());
        verify(productoRepository).save(argThat(producto ->
                producto.getNombre().equals("Taza premium")
                        && producto.isPublicado()
                        && producto.getStock() == 12
        ));
    }

    @Test
    @DisplayName("RN-01: Rechaza guardar insumo cuando todas las etiquetas enviadas son falsas")
    void shouldThrowIllegalArgumentException_whenAllCategoryTagsAreFalse() {
        // ARRANGE
        InsumoRequest request = new InsumoRequest();
        request.setNombre("Remera lisa");
        request.setPersonalizable(false);
        request.setBasico(false);
        request.setDisenoListo(false);

        // ACT & ASSERT
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> insumoService.guardarInsumo(request));

        assertEquals("Debe seleccionar al menos una etiqueta para el producto", ex.getMessage());
        verify(productoRepository, never()).save(any(Producto.class));
    }

    @Test
    @DisplayName("CA-02: Guarda el producto respetando las etiquetas personalizable, básico y diseño listo")
    void shouldSaveProductWithCustomAndBasicTags_whenFlagsAreProvided() {
        // ARRANGE
        InsumoRequest request = new InsumoRequest();
        request.setNombre("Taza blanca");
        request.setCantidad(10);
        request.setPersonalizable(true);
        request.setBasico(true);
        request.setDisenoListo(false);
        request.setPublicarEnTienda(true);

        when(productoRepository.findByNombreIgnoreCase("Taza blanca")).thenReturn(Optional.empty());
        when(productoRepository.save(any(Producto.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // ACT
        Producto guardado = insumoService.guardarInsumo(request);

        // ASSERT
        assertTrue(guardado.isPersonalizable());
        assertTrue(guardado.isBasico());
        assertFalse(guardado.isDisenoListo());
        verify(productoRepository).save(argThat(p -> p.isPersonalizable() && p.isBasico() && !p.isDisenoListo()));
    }

    @Test
    @DisplayName("CA-02: Sincroniza las etiquetas remera y taza al persistir el producto")
    void shouldSynchronizeTshirtAndMugTags_whenSavingProduct() {
        // ARRANGE
        InsumoRequest request = new InsumoRequest();
        request.setNombre("Spun Algodón Premium");
        request.setCantidad(15);
        request.setPersonalizable(true);
        request.setRemera(true);
        request.setTaza(false);
        request.setPublicarEnTienda(true);

        when(productoRepository.findByNombreIgnoreCase("Spun Algodón Premium")).thenReturn(Optional.empty());
        when(productoRepository.save(any(Producto.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // ACT
        Producto guardado = insumoService.guardarInsumo(request);

        // ASSERT
        assertTrue(guardado.isRemera());
        assertFalse(guardado.isTaza());
        verify(productoRepository).save(argThat(p -> p.isRemera() && !p.isTaza()));
    }

    @Test
    @DisplayName("CA-05: Normaliza etiqueta dinámica Campera y clasifica Básicos sin marcar Remera ni Diseños listos")
    void shouldNormalizeAndSaveCustomTagAndBasicCatalogClassification_whenCamperaSaved() {
        // ARRANGE
        InsumoRequest request = new InsumoRequest();
        request.setNombre("Campera Friza Negra");
        request.setCantidad(8);
        request.setMinimo(2);
        request.setUnidad("unid");
        request.setPrecio(38000.0);
        request.setPersonalizable(false);
        request.setBasico(true);
        request.setDisenoListo(false);
        request.setTaza(false);
        request.setEtiqueta("  campera  ");
        request.setPublicarEnTienda(true);

        when(productoRepository.findByNombreIgnoreCase("Campera Friza Negra")).thenReturn(Optional.empty());
        when(productoRepository.save(any(Producto.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // ACT
        Producto guardado = insumoService.guardarInsumo(request);

        // ASSERT
        assertEquals("Campera", guardado.getEtiqueta());
        assertTrue(guardado.isBasico());
        assertFalse(guardado.isPersonalizable());
        assertFalse(guardado.isDisenoListo());
        assertFalse(guardado.isRemera());
        assertFalse(guardado.isTaza());
        assertEquals(TipoProducto.FISICO_LISO, guardado.getTipo());
        assertEquals(CategoriaProducto.TEXTIL, guardado.getCategoriaComercial());
    }

    @Test
    @DisplayName("CA-05: Clasifica Campera en Personalizar como FISICO_PERSONALIZADO TEXTIL y conserva etiqueta en update parcial")
    void shouldClassifyCustomizableCamperaAndPreserveTagOnPartialUpdate_whenSavedAndPartiallyUpdated() {
        // ARRANGE
        Producto existente = new Producto();
        existente.setId(44);
        existente.setNombre("Campera Deportiva");
        existente.setStock(5);
        existente.setEtiqueta("Campera");
        existente.setPersonalizable(true);
        existente.setBasico(false);
        existente.setTipo(TipoProducto.FISICO_PERSONALIZADO);
        existente.setCategoriaComercial(CategoriaProducto.TEXTIL);

        when(productoRepository.findById(44)).thenReturn(Optional.of(existente));
        when(productoRepository.save(any(Producto.class))).thenAnswer(invocation -> invocation.getArgument(0));

        InsumoRequest partial = new InsumoRequest();
        partial.setNombre("Campera Deportiva");
        partial.setCantidad(4);
        partial.setPublicarEnTienda(true);

        // ACT
        Producto actualizado = insumoService.actualizarInsumo(44, partial);

        // ASSERT
        assertEquals("Campera", actualizado.getEtiqueta());
        assertTrue(actualizado.isPersonalizable());
        assertEquals(TipoProducto.FISICO_PERSONALIZADO, actualizado.getTipo());
        assertEquals(CategoriaProducto.TEXTIL, actualizado.getCategoriaComercial());
    }

    @Test
    @DisplayName("CA-06: Guarda talles como NULL cuando un producto sin talles (ej: Vaso) se crea vacío")
    void shouldPersistEmptyTallesAsNull_whenProductHasNoSizes() {
        // ARRANGE
        InsumoRequest request = new InsumoRequest();
        request.setNombre("Vaso Térmico 500ml");
        request.setCantidad(20);
        request.setMinimo(5);
        request.setUnidad("unid");
        request.setPrecio(14500.0);
        request.setBasico(true);
        request.setEtiqueta("Vaso");
        request.setTalles(java.util.List.of());
        request.setPublicarEnTienda(true);

        when(productoRepository.findByNombreIgnoreCase("Vaso Térmico 500ml")).thenReturn(Optional.empty());
        when(productoRepository.save(any(Producto.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // ACT
        Producto guardado = insumoService.guardarInsumo(request);

        // ASSERT
        assertNull(guardado.getTalles());
        assertTrue(guardado.getTallesDisponibles().isEmpty());
    }

    @Test
    @DisplayName("CA-06: Normaliza, deduplica y guarda talles configurados manualmente en una prenda")
    void shouldNormalizeAndSaveCustomTalles_whenApparelSizesAreProvided() {
        // ARRANGE
        InsumoRequest request = new InsumoRequest();
        request.setNombre("Buzo Canguro Friza");
        request.setCantidad(10);
        request.setMinimo(2);
        request.setUnidad("unid");
        request.setPrecio(42000.0);
        request.setPersonalizable(true);
        request.setEtiqueta("Buzo");
        request.setTalles(java.util.List.of("  S ", "M", "s", "XL", "Niños 8 "));
        request.setPublicarEnTienda(true);

        when(productoRepository.findByNombreIgnoreCase("Buzo Canguro Friza")).thenReturn(Optional.empty());
        when(productoRepository.save(any(Producto.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // ACT
        Producto guardado = insumoService.guardarInsumo(request);

        // ASSERT
        assertEquals("S,M,XL,Niños 8", guardado.getTalles());
        assertEquals(java.util.List.of("S", "M", "XL", "Niños 8"), guardado.getTallesDisponibles());
    }

    @Test
    @DisplayName("CA-06: Actualización parcial (talles null) conserva talles y edición con lista vacía los limpia")
    void shouldPreserveOrClearTallesCorrectlyOnUpdate_whenNullVsEmptyListProvided() {
        // ARRANGE
        Producto existente = new Producto();
        existente.setId(77);
        existente.setNombre("Campera Rompeviento");
        existente.setStock(6);
        existente.setEtiqueta("Campera");
        existente.setBasico(true);
        existente.setTalles("S,M,L");

        when(productoRepository.findById(77)).thenReturn(Optional.of(existente));
        when(productoRepository.save(any(Producto.class))).thenAnswer(invocation -> invocation.getArgument(0));

        InsumoRequest partialToggle = new InsumoRequest();
        partialToggle.setNombre("Campera Rompeviento");
        partialToggle.setCantidad(6);
        partialToggle.setPublicarEnTienda(false);
        partialToggle.setTalles(null);

        InsumoRequest clearSizes = new InsumoRequest();
        clearSizes.setNombre("Campera Rompeviento");
        clearSizes.setCantidad(6);
        clearSizes.setBasico(true);
        clearSizes.setEtiqueta("Campera");
        clearSizes.setTalles(java.util.List.of());

        // ACT & ASSERT
        Producto trasToggle = insumoService.actualizarInsumo(77, partialToggle);
        assertEquals("S,M,L", trasToggle.getTalles());
        assertEquals(java.util.List.of("S", "M", "L"), trasToggle.getTallesDisponibles());

        Producto trasLimpiar = insumoService.actualizarInsumo(77, clearSizes);
        assertNull(trasLimpiar.getTalles());
        assertTrue(trasLimpiar.getTallesDisponibles().isEmpty());
    }

    @Test
    @DisplayName("Mayorista Individual: Guarda precio mayorista y mínimo personalizado al crear producto")
    void shouldSaveCustomWholesalePriceAndMinimum_whenCreatingProduct() {
        // ARRANGE
        InsumoRequest request = new InsumoRequest();
        request.setNombre("Taza Sublimable");
        request.setCantidad(30);
        request.setMinimo(5);
        request.setUnidad("unid");
        request.setPrecio(6500.0);
        request.setPrecioMayorista(5000.0);
        request.setCantidadMinimaMayorista(6);
        request.setTaza(true);
        request.setEtiqueta("Taza");
        request.setPublicarEnTienda(true);

        when(productoRepository.findByNombreIgnoreCase("Taza Sublimable")).thenReturn(Optional.empty());
        when(productoRepository.save(any(Producto.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // ACT
        Producto guardado = insumoService.guardarInsumo(request);

        // ASSERT
        assertEquals(5000.0, guardado.getPrecioMayorista());
        assertEquals(6, guardado.getCantidadMinimaMayorista());
    }

    @Test
    @DisplayName("Mayorista Individual: Crear producto sin precio mayorista deja cantidadMinimaMayorista en null")
    void shouldLeaveWholesaleMinimumNull_whenCreatingProductWithoutWholesalePrice() {
        // ARRANGE
        InsumoRequest request = new InsumoRequest();
        request.setNombre("Gorra Trucker");
        request.setCantidad(15);
        request.setMinimo(3);
        request.setUnidad("unid");
        request.setPrecio(8000.0);
        request.setBasico(true);
        request.setEtiqueta("Gorra");
        request.setPublicarEnTienda(true);

        when(productoRepository.findByNombreIgnoreCase("Gorra Trucker")).thenReturn(Optional.empty());
        when(productoRepository.save(any(Producto.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // ACT
        Producto guardado = insumoService.guardarInsumo(request);

        // ASSERT
        assertNull(guardado.getPrecioMayorista());
        assertNull(guardado.getCantidadMinimaMayorista());
    }

    @Test
    @DisplayName("Mayorista Individual: Rechaza precio mayorista >= precio minorista o mínimo < 1")
    void shouldRejectInvalidWholesalePriceOrMinimum_whenSavingProduct() {
        // ARRANGE
        InsumoRequest reqPrecioInvalido = new InsumoRequest();
        reqPrecioInvalido.setNombre("Buzo Test");
        reqPrecioInvalido.setPrecio(10000.0);
        reqPrecioInvalido.setPrecioMayorista(10000.0);
        reqPrecioInvalido.setCantidadMinimaMayorista(5);
        reqPrecioInvalido.setBasico(true);
        reqPrecioInvalido.setEtiqueta("Buzo");

        InsumoRequest reqMinimoInvalido = new InsumoRequest();
        reqMinimoInvalido.setNombre("Buzo Test 2");
        reqMinimoInvalido.setPrecio(10000.0);
        reqMinimoInvalido.setPrecioMayorista(8000.0);
        reqMinimoInvalido.setCantidadMinimaMayorista(0);
        reqMinimoInvalido.setBasico(true);
        reqMinimoInvalido.setEtiqueta("Buzo");

        // ACT & ASSERT
        IllegalArgumentException exPrecio = assertThrows(IllegalArgumentException.class,
                () -> insumoService.guardarInsumo(reqPrecioInvalido));
        assertEquals("El precio mayorista debe ser menor al precio minorista", exPrecio.getMessage());

        IllegalArgumentException exMin = assertThrows(IllegalArgumentException.class,
                () -> insumoService.guardarInsumo(reqMinimoInvalido));
        assertEquals("La cantidad mínima mayorista debe ser mayor o igual a 1", exMin.getMessage());
        verify(productoRepository, never()).save(any(Producto.class));
    }
}
