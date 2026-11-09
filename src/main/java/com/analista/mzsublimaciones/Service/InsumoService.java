package com.analista.mzsublimaciones.Service;

import com.analista.mzsublimaciones.Model.Producto;
import com.analista.mzsublimaciones.Model.ProductoVariante;
import com.analista.mzsublimaciones.Repository.ProductoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Service
public class InsumoService {

    private final ProductoRepository productoRepository;

    public InsumoService(ProductoRepository productoRepository) {
        this.productoRepository = productoRepository;
    }

    public List<Producto> listarInsumos() {
        return productoRepository.findAll();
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
        boolean remera = Boolean.TRUE.equals(request.getRemera());
        boolean taza = Boolean.TRUE.equals(request.getTaza());

        if (request.getPersonalizable() == null && request.getBasico() == null && request.getDisenoListo() == null
                && request.getRemera() == null && request.getTaza() == null) {
            personalizable = true;
        } else if (!personalizable && !basico && !disenoListo && !remera && !taza) {
            throw new IllegalArgumentException("Debe seleccionar al menos una etiqueta para el producto");
        }

        Producto producto = productoRepository.findByNombreIgnoreCase(nombre).orElseGet(Producto::new);
        producto.setNombre(nombre);
        producto.setStock(valorEntero(request.getCantidad(), producto.getStock()));
        producto.setMinimo(valorEntero(request.getMinimo(), producto.getMinimo()));
        producto.setUnidad(normalizarTexto(request.getUnidad(), producto.getUnidad()));
        producto.setCategoria(normalizarTexto(request.getCategoria(), producto.getCategoria() != null ? producto.getCategoria() : "Sublimación"));
        producto.setPrecio(valorDecimal(request.getPrecio(), producto.getPrecio()));
        if (request.getPrecioMayorista() != null) {
            producto.setPrecioMayorista(request.getPrecioMayorista() > 0 ? request.getPrecioMayorista() : null);
        }
        if (request.getCantidadMinimaMayorista() != null) {
            producto.setCantidadMinimaMayorista(Math.max(request.getCantidadMinimaMayorista(), 1));
        } else if (producto.getCantidadMinimaMayorista() == null) {
            producto.setCantidadMinimaMayorista(10);
        }
        producto.setProveedor(normalizarTexto(request.getProveedor(), producto.getProveedor()));
        producto.setPersonalizable(personalizable);
        producto.setBasico(basico);
        producto.setDisenoListo(disenoListo);
        producto.setRemera(remera);
        producto.setTaza(taza);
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

        if (request.getPersonalizable() != null || request.getBasico() != null || request.getDisenoListo() != null
                || request.getRemera() != null || request.getTaza() != null) {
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

        producto.setPrecio(valorDecimal(request.getPrecio(), producto.getPrecio()));
        if (request.getPrecioMayorista() != null) {
            producto.setPrecioMayorista(request.getPrecioMayorista() > 0 ? request.getPrecioMayorista() : null);
        }
        if (request.getCantidadMinimaMayorista() != null) {
            producto.setCantidadMinimaMayorista(Math.max(request.getCantidadMinimaMayorista(), 1));
        } else if (producto.getCantidadMinimaMayorista() == null) {
            producto.setCantidadMinimaMayorista(10);
        }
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

    @Transactional
    public String eliminarInsumo(Integer id) {
        Producto producto = obtenerInsumo(id);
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
