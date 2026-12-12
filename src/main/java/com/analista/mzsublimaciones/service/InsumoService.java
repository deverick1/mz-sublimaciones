package com.analista.mzsublimaciones.service;

import com.analista.mzsublimaciones.dto.request.InsumoRequest;
import com.analista.mzsublimaciones.model.CategoriaProducto;
import com.analista.mzsublimaciones.model.Producto;
import com.analista.mzsublimaciones.model.ProductoVariante;
import com.analista.mzsublimaciones.model.TipoProducto;
import com.analista.mzsublimaciones.repository.ProductoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class InsumoService {

    private final ProductoRepository productoRepository;

    public InsumoService(ProductoRepository productoRepository) {
        this.productoRepository = productoRepository;
    }

    public List<Producto> listarInsumos() {
        return productoRepository.findByActivoTrueOrderByNombreAsc()
                .stream()
                .filter(p -> p.getTipo() != TipoProducto.DIGITAL_PACK)
                .toList();
    }

    public Producto obtenerInsumo(Integer id) {
        return productoRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Insumo/Producto no encontrado: " + id));
    }

    @Transactional
    public Producto guardarInsumo(InsumoRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("La solicitud del insumo no puede ser nula");
        }

        String nombre = normalizarTexto(request.getNombre());
        if (nombre.isBlank()) {
            throw new IllegalArgumentException("El nombre del insumo es obligatorio");
        }

        boolean personalizable = Boolean.TRUE.equals(request.getPersonalizable());
        boolean basico = Boolean.TRUE.equals(request.getBasico());
        boolean disenoListo = Boolean.TRUE.equals(request.getDisenoListo());
        boolean remeraExplicit = request.getRemera() != null;
        boolean remera = Boolean.TRUE.equals(request.getRemera());
        boolean taza = Boolean.TRUE.equals(request.getTaza());

        if (request.getPersonalizable() == null && request.getBasico() == null && request.getDisenoListo() == null
                && request.getRemera() == null && request.getTaza() == null) {
            personalizable = true;
        } else if (!personalizable && !basico && !disenoListo && !remera && !taza) {
            throw new IllegalArgumentException("Debe seleccionar al menos una etiqueta para el producto");
        }

        String etiquetaNormalizada = normalizarEtiqueta(request.getEtiqueta());
        String etiqueta = !etiquetaNormalizada.isEmpty()
                ? etiquetaNormalizada
                : inferirEtiquetaDefault(taza, disenoListo, remera);
        if (!remeraExplicit && etiqueta.toLowerCase(Locale.ROOT).startsWith("remera")) {
            remera = true;
        }

        Producto producto = productoRepository.findByNombreIgnoreCase(nombre).orElseGet(Producto::new);
        boolean esCreacion = producto.getId() == 0;
        producto.setNombre(nombre);
        producto.setStock(valorEntero(request.getCantidad(), producto.getStock()));
        producto.setMinimo(valorEntero(request.getMinimo(), producto.getMinimo()));
        producto.setUnidad(normalizarTexto(request.getUnidad(), producto.getUnidad()));
        producto.setCategoria(normalizarTexto(request.getCategoria(), producto.getCategoria() != null ? producto.getCategoria() : "Sublimación"));
        producto.setEtiqueta(etiqueta);
        producto.setPrecio(valorDecimal(request.getPrecio(), producto.getPrecio()));
        if (producto.getPrecioFijo() != null && request.getPrecio() != null) {
            producto.setPrecioFijo(BigDecimal.valueOf(producto.getPrecio()).setScale(2, RoundingMode.HALF_UP));
        }
        aplicarDescuentoMayorista(producto, request, esCreacion);
        producto.setProveedor(normalizarTexto(request.getProveedor(), producto.getProveedor()));
        producto.setPersonalizable(personalizable);
        producto.setBasico(basico);
        producto.setDisenoListo(disenoListo);
        producto.setRemera(remera);
        producto.setTaza(taza);
        producto.setActivo(true);
        sincronizarClasificacionComercial(producto);
        if (request.getTalles() != null) {
            producto.setTalles(serializarTalles(request.getTalles()));
        }
        if (request.getFoto() != null && !request.getFoto().isBlank()) {
            producto.setFoto(request.getFoto());
        }
        if (request.getPublicarEnTienda() != null) {
            producto.setPublicado(request.getPublicarEnTienda() && producto.getStock() > 0);
        }

        actualizarVariantes(producto, request.getFotosPorColor());

        return productoRepository.save(producto);
    }

    @Transactional
    public Producto actualizarInsumo(Integer id, InsumoRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("La solicitud del insumo no puede ser nula");
        }

        Producto producto = obtenerInsumo(id);
        producto.setNombre(normalizarTexto(request.getNombre(), producto.getNombre()));
        producto.setStock(valorEntero(request.getCantidad(), producto.getStock()));
        producto.setMinimo(valorEntero(request.getMinimo(), producto.getMinimo()));
        producto.setUnidad(normalizarTexto(request.getUnidad(), producto.getUnidad()));
        producto.setCategoria(normalizarTexto(request.getCategoria(), producto.getCategoria() != null ? producto.getCategoria() : "Sublimación"));

        boolean cambiaronFlags = request.getPersonalizable() != null || request.getBasico() != null
                || request.getDisenoListo() != null || request.getRemera() != null || request.getTaza() != null;

        if (cambiaronFlags) {
            boolean personalizable = Boolean.TRUE.equals(request.getPersonalizable());
            boolean basico = Boolean.TRUE.equals(request.getBasico());
            boolean disenoListo = Boolean.TRUE.equals(request.getDisenoListo());
            boolean remera = request.getRemera() != null ? Boolean.TRUE.equals(request.getRemera()) : producto.isRemera();
            boolean taza = request.getTaza() != null ? Boolean.TRUE.equals(request.getTaza()) : producto.isTaza();
            if (!personalizable && !basico && !disenoListo && !remera && !taza) {
                throw new IllegalArgumentException("Debe seleccionar al menos una etiqueta para el producto");
            }
            producto.setPersonalizable(personalizable);
            producto.setBasico(basico);
            producto.setDisenoListo(disenoListo);
            producto.setRemera(remera);
            producto.setTaza(taza);
        }

        String etiquetaReq = normalizarEtiqueta(request.getEtiqueta());
        if (!etiquetaReq.isEmpty()) {
            producto.setEtiqueta(etiquetaReq);
            if (request.getRemera() == null) {
                producto.setRemera(etiquetaReq.toLowerCase(Locale.ROOT).startsWith("remera"));
            }
        } else if ((producto.getEtiqueta() == null || producto.getEtiqueta().isBlank()) && cambiaronFlags) {
            producto.setEtiqueta(inferirEtiquetaDefault(producto.isTaza(), producto.isDisenoListo(), producto.isRemera()));
        }

        if (cambiaronFlags || !etiquetaReq.isEmpty()) {
            sincronizarClasificacionComercial(producto);
        }
        if (request.getTalles() != null) {
            producto.setTalles(serializarTalles(request.getTalles()));
        }

        producto.setPrecio(valorDecimal(request.getPrecio(), producto.getPrecio()));
        if (producto.getPrecioFijo() != null && request.getPrecio() != null) {
            producto.setPrecioFijo(BigDecimal.valueOf(producto.getPrecio()).setScale(2, RoundingMode.HALF_UP));
        }
        aplicarDescuentoMayorista(producto, request, false);
        producto.setProveedor(normalizarTexto(request.getProveedor(), producto.getProveedor()));
        if (request.getFoto() != null) {
            producto.setFoto(normalizarTexto(request.getFoto(), producto.getFoto()));
        }
        if (request.getPublicarEnTienda() != null) {
            producto.setPublicado(request.getPublicarEnTienda() && producto.getStock() > 0);
        }

        actualizarVariantes(producto, request.getFotosPorColor());

        return productoRepository.save(producto);
    }

    public static String normalizarEtiqueta(String raw) {
        if (raw == null) {
            return "";
        }
        String collapsed = raw.trim().replaceAll("\\s+", " ");
        if (collapsed.isEmpty()) {
            return "";
        }
        if (collapsed.length() > 60) {
            collapsed = collapsed.substring(0, 60).trim();
        }
        if (collapsed.equals(collapsed.toLowerCase(Locale.ROOT))) {
            return collapsed.substring(0, 1).toUpperCase(Locale.ROOT) + collapsed.substring(1);
        }
        return collapsed;
    }

    public static String serializarTalles(java.util.List<String> talles) {
        if (talles == null || talles.isEmpty()) {
            return null;
        }
        java.util.Map<String, String> unicos = new java.util.LinkedHashMap<>();
        for (String raw : talles) {
            if (raw == null) {
                continue;
            }
            String limpio = raw.trim().replace(",", "").replaceAll("\\s+", " ");
            if (limpio.isEmpty()) {
                continue;
            }
            if (limpio.length() > 20) {
                limpio = limpio.substring(0, 20).trim();
            }
            unicos.putIfAbsent(limpio.toLowerCase(Locale.ROOT), limpio);
            if (unicos.size() >= 20) {
                break;
            }
        }
        if (unicos.isEmpty()) {
            return null;
        }
        String joined = String.join(",", unicos.values());
        return joined.length() > 255 ? joined.substring(0, 255) : joined;
    }

    private String inferirEtiquetaDefault(boolean taza, boolean disenoListo, boolean remera) {
        if (taza) return "Taza";
        if (disenoListo) return "Pack digital";
        if (remera) return "Remera";
        return "Prenda";
    }

    private void sincronizarClasificacionComercial(Producto producto) {
        if (producto.isDisenoListo() && !producto.isPersonalizable() && !producto.isBasico() && !producto.isTaza()) {
            producto.setCategoriaComercial(CategoriaProducto.DIGITAL);
            producto.setTipo(TipoProducto.DIGITAL_PACK);
            return;
        }
        producto.setCategoriaComercial((producto.isTaza() && !producto.isBasico()) ? CategoriaProducto.TAZA : CategoriaProducto.TEXTIL);
        producto.setTipo(producto.isPersonalizable() ? TipoProducto.FISICO_PERSONALIZADO : TipoProducto.FISICO_LISO);
    }

    @Transactional
    public String eliminarInsumo(Integer id) {
        Producto producto = obtenerInsumo(id);
        boolean tieneHistorial = productoRepository.countPedidosAsociados(producto.getId()) > 0
                || productoRepository.countItemsPedidoAsociados(producto.getId()) > 0;
        if (tieneHistorial) {
            producto.setActivo(false);
            producto.setPublicado(false);
            productoRepository.save(producto);
            return "Insumo archivado correctamente (conservado por historial de pedidos)";
        }
        productoRepository.delete(producto);
        return "Insumo eliminado correctamente";
    }

    private void actualizarVariantes(Producto producto, Map<String, String> fotosPorColor) {
        if (fotosPorColor == null) return;

        for (Map.Entry<String, String> entry : fotosPorColor.entrySet()) {
            String color = entry.getKey().trim();
            if (color.isBlank()) continue;

            ProductoVariante variante = producto.getVariantes().stream()
                    .filter(v -> color.equalsIgnoreCase(v.getColor()))
                    .findFirst()
                    .orElse(null);

            if (variante == null) {
                variante = new ProductoVariante();
                variante.setColor(color);
                variante.setStock(producto.getStock());
                variante.setFoto(entry.getValue());
                producto.agregarVariante(variante);
            } else {
                if (entry.getValue() != null && !entry.getValue().isBlank()) {
                    variante.setFoto(entry.getValue());
                }
            }
        }
    }

    private void aplicarDescuentoMayorista(Producto producto, InsumoRequest request, boolean esCreacion) {
        if (Boolean.TRUE.equals(request.getLimpiarPrecioMayorista())
                || (request.getPrecioMayorista() != null && request.getPrecioMayorista() <= 0)) {
            producto.setPrecioMayorista(null);
            producto.setCantidadMinimaMayorista(null);
            return;
        }

        if (request.getPrecioMayorista() != null && request.getPrecioMayorista() > 0) {
            if (producto.getPrecio() > 0 && request.getPrecioMayorista() >= producto.getPrecio()) {
                throw new IllegalArgumentException("El precio mayorista debe ser menor al precio minorista");
            }
            if (request.getCantidadMinimaMayorista() != null && request.getCantidadMinimaMayorista() < 1) {
                throw new IllegalArgumentException("La cantidad mínima mayorista debe ser mayor o igual a 1");
            }
            producto.setPrecioMayorista(request.getPrecioMayorista());
            Integer minReq = request.getCantidadMinimaMayorista();
            if (minReq != null) {
                producto.setCantidadMinimaMayorista(minReq);
            } else if (producto.getCantidadMinimaMayorista() == null || producto.getCantidadMinimaMayorista() < 1) {
                producto.setCantidadMinimaMayorista(PricingEngineService.DEFAULT_MINIMO_MAYORISTA);
            }
            return;
        }

        if (esCreacion) {
            producto.setCantidadMinimaMayorista(null);
            return;
        }

        if (request.getCantidadMinimaMayorista() != null) {
            if (request.getCantidadMinimaMayorista() < 1) {
                throw new IllegalArgumentException("La cantidad mínima mayorista debe ser mayor o igual a 1");
            }
            producto.setCantidadMinimaMayorista(request.getCantidadMinimaMayorista());
        }
        if (producto.getPrecioMayorista() != null && producto.getPrecio() > 0
                && producto.getPrecioMayorista() >= producto.getPrecio()) {
            throw new IllegalArgumentException("El precio mayorista debe ser menor al precio minorista");
        }
    }

    private String normalizarTexto(String valor) {
        return normalizarTexto(valor, "");
    }

    private String normalizarTexto(String valor, String porDefecto) {
        if (valor == null) {
            return porDefecto;
        }

        String texto = valor.trim();
        return texto.isBlank() ? porDefecto : texto;
    }

    private int valorEntero(Integer valor, int porDefecto) {
        return valor == null ? porDefecto : Math.max(valor, 0);
    }

    private double valorDecimal(Double valor, double porDefecto) {
        return valor == null ? porDefecto : Math.max(valor, 0);
    }
}
