package com.analista.mzsublimaciones;

import com.analista.mzsublimaciones.Dto.ProductoAdminRequest;
import com.analista.mzsublimaciones.Dto.ProductoAdminResponse;
import com.analista.mzsublimaciones.Model.CategoriaInsumo;
import com.analista.mzsublimaciones.Model.CategoriaProducto;
import com.analista.mzsublimaciones.Model.InsumoBase;
import com.analista.mzsublimaciones.Model.Producto;
import com.analista.mzsublimaciones.Model.TecnicaEstampado;
import com.analista.mzsublimaciones.Model.TipoProducto;
import com.analista.mzsublimaciones.Repository.InsumoBaseRepository;
import com.analista.mzsublimaciones.Repository.ProductoRepository;
import com.analista.mzsublimaciones.Service.CatalogoProductoService;
import com.analista.mzsublimaciones.Service.ProductoPublicDto;
import com.analista.mzsublimaciones.Storage.ObjectStorageService;
import com.analista.mzsublimaciones.Storage.ObjectUploadResult;
import com.analista.mzsublimaciones.Storage.StorageVisibility;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Unit test suite for {@link CatalogoProductoService} following ATDD and AAA pattern.
 * Covers Acceptance Criteria CA-06, CA-07 and Business Rules RN-06, RN-07 of [M02].
 */
class CatalogoProductoServiceTest {

    private ProductoRepository productoRepository;
    private InsumoBaseRepository insumoBaseRepository;
    private ObjectStorageService objectStorageService;
    private CatalogoProductoService catalogoProductoService;

    @BeforeEach
    void setUp() {
        productoRepository = mock(ProductoRepository.class);
        insumoBaseRepository = mock(InsumoBaseRepository.class);
        objectStorageService = mock(ObjectStorageService.class);
        catalogoProductoService = new CatalogoProductoService(
                productoRepository,
                insumoBaseRepository,
                objectStorageService
        );
    }

    @Test
    @DisplayName("CA-06: Crea producto v3.1 con metadata tipada en BigDecimal y vínculo a InsumoBase")
    void shouldCreateProductWithV3MetadataAndLinkedInsumoBase_whenValidAdminRequestProvided() {
        // ARRANGE
        InsumoBase insumo = new InsumoBase();
        insumo.setId(3L);
        insumo.setNombre("Remera Spun Blanca L");
        insumo.setCategoria(CategoriaInsumo.TEXTIL_SUBLIMACION);
        insumo.setStockActual(20);
        insumo.setActivo(true);

        ProductoAdminRequest request = new ProductoAdminRequest(
                "Remera Personalizada Spun",
                "Sublimación full color",
                TipoProducto.FISICO_PERSONALIZADO,
                CategoriaProducto.TEXTIL,
                TecnicaEstampado.SUBLIMACION,
                new BigDecimal("11000.00"),
                new BigDecimal("8542.00"),
                3L,
                true,
                true
        );

        when(insumoBaseRepository.findById(3L)).thenReturn(Optional.of(insumo));
        when(productoRepository.save(any(Producto.class))).thenAnswer(invocation -> {
            Producto saved = invocation.getArgument(0);
            saved.setId(21);
            return saved;
        });

        // ACT
        ProductoAdminResponse response = catalogoProductoService.crearAdmin(request);

        // ASSERT
        assertNotNull(response);
        assertEquals(21, response.id());
        assertEquals(TipoProducto.FISICO_PERSONALIZADO, response.tipo());
        assertEquals(CategoriaProducto.TEXTIL, response.categoriaComercial());
        assertEquals(TecnicaEstampado.SUBLIMACION, response.tecnicaDefault());
        assertEquals(new BigDecimal("11000.00"), response.precioFijo());
        assertEquals(new BigDecimal("8542.00"), response.costoFijo());
        assertEquals(3L, response.insumoBaseId());
        assertTrue(response.activo());
    }

    @Test
    @DisplayName("CA-06 / RN-07: Sube portada PNG válida a ObjectStorageService público y limpia portada anterior")
    void shouldUploadPublicCoverAndDeletePreviousKey_whenValidPngUploaded() throws IOException {
        // ARRANGE
        Producto producto = new Producto();
        producto.setId(15);
        producto.setNombre("Remera Sublimada");
        producto.setImagenPortadaUrl("/storage/public/portadas/anterior.png");
        producto.setActivo(true);

        byte[] pngHeader = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x01};
        MockMultipartFile file = new MockMultipartFile("file", "portada.png", "image/png", pngHeader);

        when(productoRepository.findById(15)).thenReturn(Optional.of(producto));
        when(objectStorageService.upload(
                eq(StorageVisibility.PUBLIC),
                eq("portadas"),
                eq("portada.png"),
                eq("image/png"),
                any(InputStream.class),
                anyLong()
        )).thenReturn(new ObjectUploadResult(
                "public/portadas/nueva-uuid.png",
                "image/png",
                pngHeader.length,
                "/storage/public/portadas/nueva-uuid.png"
        ));
        when(productoRepository.save(any(Producto.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // ACT
        ProductoAdminResponse response = catalogoProductoService.actualizarPortada(15, file);

        // ASSERT
        assertEquals("/storage/public/portadas/nueva-uuid.png", response.imagenPortadaUrl());
        verify(objectStorageService).deleteIfExists("public/portadas/anterior.png");
    }

    @ParameterizedTest(name = "CA-06 / RN-07: Rechaza portada inválida ({0})")
    @ValueSource(strings = {"vacio", "texto-plano", "png-excedido"})
    @DisplayName("CA-06 / RN-07: Rechaza con 400 BAD_REQUEST portadas vacías, de formato inválido o > 5 MB")
    void shouldRejectCoverUploadWithBadRequest_whenFileIsInvalid(String scenario) {
        // ARRANGE
        MockMultipartFile file;
        String expectedMessage;
        switch (scenario) {
            case "vacio" -> {
                file = new MockMultipartFile("file", "vacia.png", "image/png", new byte[0]);
                expectedMessage = "El archivo de portada es obligatorio";
            }
            case "texto-plano" -> {
                file = new MockMultipartFile("file", "fake.png", "image/png",
                        "no-soy-imagen".getBytes(StandardCharsets.UTF_8));
                expectedMessage = "La portada debe ser una imagen PNG o JPEG válida";
            }
            default -> {
                byte[] oversized = new byte[(5 * 1024 * 1024) + 1];
                oversized[0] = (byte) 0x89;
                oversized[1] = 0x50;
                oversized[2] = 0x4E;
                oversized[3] = 0x47;
                file = new MockMultipartFile("file", "gigante.png", "image/png", oversized);
                expectedMessage = "La portada no puede superar los 5 MB";
            }
        }

        // ACT & ASSERT
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                catalogoProductoService.actualizarPortada(15, file));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertEquals(expectedMessage, ex.getReason());
        verifyNoInteractions(objectStorageService);
    }

    @Test
    @DisplayName("CA-07: Filtra catálogo público por categoría/tipo y marca disponibleBajoProduccion si stock <= 0")
    void shouldFilterPublicCatalogAndFlagBajoProduccion_whenStockIsZeroOrNegative() {
        // ARRANGE
        InsumoBase sinStock = new InsumoBase();
        sinStock.setId(8L);
        sinStock.setStockActual(0);

        Producto producto = new Producto();
        producto.setId(30);
        producto.setNombre("Remera Personaliz.");
        producto.setTipo(TipoProducto.FISICO_PERSONALIZADO);
        producto.setCategoriaComercial(CategoriaProducto.TEXTIL);
        producto.setTecnicaDefault(TecnicaEstampado.SUBLIMACION);
        producto.setPrecioFijo(new BigDecimal("11000.00"));
        producto.setCostoFijo(new BigDecimal("6000.00"));
        producto.setInsumoBase(sinStock);
        producto.setPublicado(true);
        producto.setActivo(true);

        when(productoRepository.findCatalogoPublico(CategoriaProducto.TEXTIL, TipoProducto.FISICO_PERSONALIZADO))
                .thenReturn(List.of(producto));

        // ACT
        List<ProductoPublicDto> catalog = catalogoProductoService.listarCatalogoPublico(
                CategoriaProducto.TEXTIL,
                TipoProducto.FISICO_PERSONALIZADO
        );

        // ASSERT
        assertEquals(1, catalog.size());
        ProductoPublicDto dto = catalog.get(0);
        assertEquals("Remera Personaliz.", dto.getNombre());
        assertEquals(Boolean.TRUE, dto.getDisponibleBajoProduccion());
        assertEquals(new BigDecimal("11000.00"), dto.getPrecioFijo());
    }

    @Test
    @DisplayName("Mayorista Individual: Catálogo público expone mayorista válido y anula datos inválidos o de packs digitales")
    void shouldExposeValidWholesaleAndNullOutInvalidOrDigitalWholesale_whenListingPublicCatalog() {
        // ARRANGE
        Producto conMayoristaValido = new Producto();
        conMayoristaValido.setId(31);
        conMayoristaValido.setNombre("Taza Sublimable");
        conMayoristaValido.setTipo(TipoProducto.FISICO_LISO);
        conMayoristaValido.setCategoriaComercial(CategoriaProducto.TAZA);
        conMayoristaValido.setPrecioFijo(new BigDecimal("6500.00"));
        conMayoristaValido.setPrecioMayorista(5000.0);
        conMayoristaValido.setCantidadMinimaMayorista(6);
        conMayoristaValido.setStock(10);

        Producto sinMayorista = new Producto();
        sinMayorista.setId(32);
        sinMayorista.setNombre("Gorra Lisa");
        sinMayorista.setTipo(TipoProducto.FISICO_LISO);
        sinMayorista.setCategoriaComercial(CategoriaProducto.TEXTIL);
        sinMayorista.setPrecioFijo(new BigDecimal("8000.00"));
        sinMayorista.setPrecioMayorista(null);
        sinMayorista.setCantidadMinimaMayorista(10);
        sinMayorista.setStock(5);

        Producto packDigital = new Producto();
        packDigital.setId(33);
        packDigital.setNombre("Pack PDF");
        packDigital.setTipo(TipoProducto.DIGITAL_PACK);
        packDigital.setCategoriaComercial(CategoriaProducto.DIGITAL);
        packDigital.setPrecioFijo(new BigDecimal("4500.00"));
        packDigital.setPrecioMayorista(3000.0);
        packDigital.setCantidadMinimaMayorista(5);

        when(productoRepository.findCatalogoPublico(null, null))
                .thenReturn(List.of(conMayoristaValido, sinMayorista, packDigital));

        // ACT
        List<ProductoPublicDto> catalog = catalogoProductoService.listarCatalogoPublico(null, null);

        // ASSERT
        assertEquals(3, catalog.size());
        assertEquals(5000.0, catalog.get(0).getPrecioMayorista());
        assertEquals(6, catalog.get(0).getCantidadMinimaMayorista());

        assertNull(catalog.get(1).getPrecioMayorista());
        assertNull(catalog.get(1).getCantidadMinimaMayorista());

        assertNull(catalog.get(2).getPrecioMayorista());
        assertNull(catalog.get(2).getCantidadMinimaMayorista());
    }

    @Test
    @DisplayName("Taza sin DTF: rechaza con 400 crear o actualizar producto TAZA con tecnicaDefault DTF")
    void shouldRejectDtfTechniqueForTazaProduct_whenCreatingOrUpdatingInAdmin() {
        // ARRANGE
        ProductoAdminRequest invalidRequest = new ProductoAdminRequest(
                "Taza Mágica",
                "Taza térmica",
                TipoProducto.FISICO_PERSONALIZADO,
                CategoriaProducto.TAZA,
                TecnicaEstampado.DTF,
                new BigDecimal("7500.00"),
                new BigDecimal("3500.00"),
                null,
                true,
                true
        );

        // ACT & ASSERT
        ResponseStatusException createEx = assertThrows(ResponseStatusException.class, () ->
                catalogoProductoService.crearAdmin(invalidRequest));
        ResponseStatusException updateEx = assertThrows(ResponseStatusException.class, () ->
                catalogoProductoService.actualizarAdmin(1, invalidRequest));

        assertEquals(HttpStatus.BAD_REQUEST, createEx.getStatusCode());
        assertEquals("Los productos tipo taza solo admiten la técnica Sublimación", createEx.getReason());
        assertEquals(HttpStatus.BAD_REQUEST, updateEx.getStatusCode());
        assertEquals("Los productos tipo taza solo admiten la técnica Sublimación", updateEx.getReason());
        verifyNoInteractions(productoRepository);
    }
}
