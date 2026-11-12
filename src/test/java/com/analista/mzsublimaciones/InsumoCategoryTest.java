package com.analista.mzsublimaciones;

import com.analista.mzsublimaciones.Model.Producto;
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
}
