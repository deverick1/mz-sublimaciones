package com.analista.mzsublimaciones;

import com.analista.mzsublimaciones.Model.Producto;
import com.analista.mzsublimaciones.Repository.ProductoRepository;
import com.analista.mzsublimaciones.Service.InsumoService;
import com.analista.mzsublimaciones.Service.InsumoRequest;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class InsumoCategoryTest {

    @Test
    void deberiaGuardarLaCategoriaDelProducto() {
        Producto producto = new Producto();
        producto.setCategoria("Sublimación");

        assertEquals("Sublimación", producto.getCategoria());
    }

    @Test
    void deberiaPublicarLosProductosNuevosPorDefecto() {
        Producto p = new Producto();

        assertTrue(p.isPublicado());
        assertNotNull(p.getFechaCreacion());
    }

    @Test
    void deberiaPublicarElProductoEnElCatalogoCuandoSeActivaLaVenta() {
        ProductoRepository productoRepository = mock(ProductoRepository.class);
        InsumoService insumoService = new InsumoService(productoRepository);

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

        Producto guardado = insumoService.guardarInsumo(request);

        assertEquals("Taza premium", guardado.getNombre());
        verify(productoRepository).save(argThat(producto ->
                producto.getNombre().equals("Taza premium")
                        && producto.isPublicado()
                        && producto.getStock() == 12
        ));
    }

    @Test
    void deberiaRechazarInsumoSiTodasLasEtiquetasSonFalsas() {
        ProductoRepository productoRepository = mock(ProductoRepository.class);
        InsumoService insumoService = new InsumoService(productoRepository);

        InsumoRequest request = new InsumoRequest();
        request.setNombre("Remera lisa");
        request.setPersonalizable(false);
        request.setBasico(false);
        request.setDisenoListo(false);

        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class, () -> {
            insumoService.guardarInsumo(request);
        });
    }

    @Test
    void deberiaGuardarInsumoConEtiquetasPersonalizableYBasico() {
        ProductoRepository productoRepository = mock(ProductoRepository.class);
        InsumoService insumoService = new InsumoService(productoRepository);

        InsumoRequest request = new InsumoRequest();
        request.setNombre("Taza blanca");
        request.setCantidad(10);
        request.setPersonalizable(true);
        request.setBasico(true);
        request.setDisenoListo(false);
        request.setPublicarEnTienda(true);

        when(productoRepository.findByNombreIgnoreCase("Taza blanca")).thenReturn(Optional.empty());
        when(productoRepository.save(any(Producto.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Producto guardado = insumoService.guardarInsumo(request);

        assertTrue(guardado.isPersonalizable());
        assertTrue(guardado.isBasico());
        assertFalse(guardado.isDisenoListo());
        verify(productoRepository).save(argThat(p -> p.isPersonalizable() && p.isBasico() && !p.isDisenoListo()));
    }

    @Test
    void deberiaGuardarYSincronizarEtiquetasRemeraYTazaEnInsumoYProductoPublico() {
        ProductoRepository productoRepository = mock(ProductoRepository.class);
        InsumoService insumoService = new InsumoService(productoRepository);

        InsumoRequest request = new InsumoRequest();
        request.setNombre("Spun Algodón Premium");
        request.setCantidad(15);
        request.setPersonalizable(true);
        request.setRemera(true);
        request.setTaza(false);
        request.setPublicarEnTienda(true);

        when(productoRepository.findByNombreIgnoreCase("Spun Algodón Premium")).thenReturn(Optional.empty());
        when(productoRepository.save(any(Producto.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Producto guardado = insumoService.guardarInsumo(request);

        assertTrue(guardado.isRemera());
        assertFalse(guardado.isTaza());
        verify(productoRepository).save(argThat(p -> p.isRemera() && !p.isTaza()));
    }
}
