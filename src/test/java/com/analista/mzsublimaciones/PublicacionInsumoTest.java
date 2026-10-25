package com.analista.mzsublimaciones;

import com.analista.mzsublimaciones.Model.Insumo;
import com.analista.mzsublimaciones.Model.producto;
import com.analista.mzsublimaciones.Repository.InsumoRepository;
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
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Reglas de publicación en el catálogo público a partir de un insumo.
 * El foco es el campo {@code publicarEnTienda}: ausente ({@code null}) no
 * debe tocar la publicación, porque casi todos los guardados parciales del
 * panel lo omiten.
 */
class PublicacionInsumoTest {

    private static final String NOMBRE = "Taza premium";

    private InsumoRepository insumoRepository;
    private ProductoRepository productoRepository;
    private InsumoService insumoService;

    @BeforeEach
    void setUp() {
        insumoRepository = mock(InsumoRepository.class);
        productoRepository = mock(ProductoRepository.class);
        insumoService = new InsumoService(insumoRepository, productoRepository);

        when(insumoRepository.save(any(Insumo.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(insumoRepository.findById(anyInt()))
                .thenAnswer(invocation -> Optional.of(insumoExistente()));
    }

    private Insumo insumoExistente() {
        Insumo insumo = new Insumo();
        insumo.setId(7);
        insumo.setNombre(NOMBRE);
        insumo.setCantidad(12);
        insumo.setMinimo(3);
        insumo.setUnidad("unidad");
        insumo.setCategoria("Tazas");
        insumo.setPrecio(1800.0);
        insumo.setProveedor("Proveedor ABC");
        return insumo;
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

    private producto productoGuardado() {
        ArgumentCaptor<producto> captor = ArgumentCaptor.forClass(producto.class);
        verify(productoRepository).save(captor.capture());
        return captor.getValue();
    }

    @Test
    @DisplayName("Un guardado sin publicarEnTienda no saca el producto de la tienda")
    void unGuardadoParcialNoDespublica() {
        when(productoRepository.findByNombreIgnoreCase(NOMBRE))
                .thenAnswer(inv -> Optional.of(productoPublicado()));

        // publicarEnTienda llega en null, como el PUT que borra la foto.
        insumoService.actualizarInsumo(7, request(null));

        assertTrue(productoGuardado().isPublicado(),
                "El producto ya estaba publicado y un guardado parcial no debe despublicarlo");
    }

    @Test
    @DisplayName("Guardar sin publicarEnTienda no crea un producto nuevo en el catálogo")
    void sinPedidoDePublicacionNoCreaProducto() {
        when(productoRepository.findByNombreIgnoreCase(NOMBRE)).thenReturn(Optional.empty());

        insumoService.actualizarInsumo(7, request(null));

        verify(productoRepository, never()).save(any(producto.class));
    }

    @Test
    @DisplayName("Un guardado sin publicarEnTienda actualiza los datos del producto publicado")
    void sinPedidoDePublicacionIgualSincronizaLosDatos() {
        when(productoRepository.findByNombreIgnoreCase(NOMBRE))
                .thenAnswer(inv -> Optional.of(productoPublicado()));

        InsumoRequest request = request(null);
        request.setPrecio(2500.0);

        insumoService.actualizarInsumo(7, request);

        producto guardado = productoGuardado();
        assertTrue(guardado.isPublicado());
        assertTrue(guardado.getPrecio() == 2500.0, "El precio tiene que reflejar el insumo");
        assertTrue(guardado.getStock() == 12, "El stock tiene que reflejar el insumo");
    }

    @Test
    @DisplayName("publicarEnTienda en false saca el producto de la tienda")
    void sePuedeDespublicar() {
        when(productoRepository.findByNombreIgnoreCase(NOMBRE))
                .thenAnswer(inv -> Optional.of(productoPublicado()));

        insumoService.actualizarInsumo(7, request(false));

        assertFalse(productoGuardado().isPublicado());
    }

    @Test
    @DisplayName("publicarEnTienda en true publica, salvo que no quede stock")
    void noSePublicaSinStock() {
        when(productoRepository.findByNombreIgnoreCase(NOMBRE)).thenReturn(Optional.empty());
        when(insumoRepository.findByNombreIgnoreCase(anyString())).thenReturn(Optional.empty());

        InsumoRequest request = request(true);
        request.setCantidad(0);

        insumoService.guardarInsumo(request);

        assertFalse(productoGuardado().isPublicado(), "Sin stock no tiene sentido publicarlo");
    }

    @Test
    @DisplayName("Guardar insumo con fotos por variante sincroniza el mapa de fotos en el producto publicado")
    void guardarInsumoConFotosPorVarianteSincronizaFotosEnProducto() {
        when(productoRepository.findByNombreIgnoreCase(NOMBRE)).thenReturn(Optional.empty());
        when(insumoRepository.findByNombreIgnoreCase(anyString())).thenReturn(Optional.empty());

        InsumoRequest request = request(true);
        request.setFotosPorColor(Map.of(
                "BLANCO", "data:image/png;base64,blanco123",
                "NEGRO", "data:image/png;base64,negro123",
                "GRIS", "data:image/png;base64,gris123"
        ));

        insumoService.guardarInsumo(request);

        producto guardado = productoGuardado();
        assertEquals(3, guardado.getFotosPorColor().size(), "El producto debe recibir las fotos de cada variante");
        assertEquals("data:image/png;base64,blanco123", guardado.getFotosPorColor().get("BLANCO"));
        assertEquals("data:image/png;base64,negro123", guardado.getFotosPorColor().get("NEGRO"));
        assertEquals("data:image/png;base64,gris123", guardado.getFotosPorColor().get("GRIS"));
    }

    @Test
    @DisplayName("Actualizar insumo con fotos por variante preserva y actualiza las fotos en el producto")
    void actualizarInsumoConFotosPorVarianteSincronizaEnProducto() {
        when(productoRepository.findByNombreIgnoreCase(NOMBRE))
                .thenAnswer(inv -> Optional.of(productoPublicado()));

        InsumoRequest request = request(null);
        request.setFotosPorColor(Map.of(
                "NEGRO", "data:image/png;base64,negroNuevo"
        ));

        insumoService.actualizarInsumo(7, request);

        producto guardado = productoGuardado();
        assertEquals("data:image/png;base64,negroNuevo", guardado.getFotosPorColor().get("NEGRO"));
    }

    @Test
    @DisplayName("Actualizar insumo con variantes dinamicas sincroniza exactamente el nuevo mapa y remueve variantes borradas")
    void actualizarInsumoConVariantesDinamicasSincronizaYRemueveVariantesEliminadasEnProducto() {
        producto existente = productoPublicado();
        existente.getFotosPorColor().put("BLANCO", "data:image/png;base64,viejoBlanco");
        existente.getFotosPorColor().put("NEGRO", "data:image/png;base64,viejoNegro");

        when(productoRepository.findByNombreIgnoreCase(NOMBRE))
                .thenAnswer(inv -> Optional.of(existente));

        InsumoRequest request = request(null);
        request.setFotosPorColor(Map.of(
                "Rojo Ferrari", "data:image/png;base64,rojo123",
                "Azul Francia", "data:image/png;base64,azul123"
        ));

        insumoService.actualizarInsumo(7, request);

        producto guardado = productoGuardado();
        assertEquals(2, guardado.getFotosPorColor().size(), "Debe reflejar exactamente las 2 nuevas variantes dinamicas");
        assertEquals("data:image/png;base64,rojo123", guardado.getFotosPorColor().get("Rojo Ferrari"));
        assertEquals("data:image/png;base64,azul123", guardado.getFotosPorColor().get("Azul Francia"));
        assertFalse(guardado.getFotosPorColor().containsKey("BLANCO"), "Variante eliminada BLANCO no debe persistir");
        assertFalse(guardado.getFotosPorColor().containsKey("NEGRO"), "Variante eliminada NEGRO no debe persistir");
    }

    private producto productoPublicado() {
        producto p = new producto();
        p.setId(3);
        p.setNombre(NOMBRE);
        p.setStock(12);
        p.setPrecio(1800.0);
        p.setCategoria("Tazas");
        p.setPublicado(true);
        return p;
    }
}
