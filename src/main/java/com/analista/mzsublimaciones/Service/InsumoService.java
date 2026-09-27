package com.analista.mzsublimaciones.Service;

import com.analista.mzsublimaciones.Model.Insumo;
import com.analista.mzsublimaciones.Model.producto;
import com.analista.mzsublimaciones.Repository.InsumoRepository;
import com.analista.mzsublimaciones.Repository.ProductoRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
public class InsumoService {

    private final InsumoRepository insumoRepository;
    private final ProductoRepository productoRepository;

    public InsumoService(InsumoRepository insumoRepository, ProductoRepository productoRepository) {
        this.insumoRepository = insumoRepository;
        this.productoRepository = productoRepository;
    }

    public List<Insumo> listarInsumos() {
        return insumoRepository.findAll();
    }

    public Insumo obtenerInsumo(Integer id) {
        return insumoRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Insumo no encontrado: " + id));
    }

    public Insumo guardarInsumo(InsumoRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("La solicitud del insumo no puede ser nula");
        }

        String nombre = normalizarTexto(request.getNombre());
        if (nombre.isBlank()) {
            throw new IllegalArgumentException("El nombre del insumo es obligatorio");
        }

        Insumo insumo = new Insumo();
        insumo.setNombre(nombre);
        insumo.setCantidad(valorEntero(request.getCantidad(), 0));
        insumo.setMinimo(valorEntero(request.getMinimo(), 0));
        insumo.setUnidad(normalizarTexto(request.getUnidad()));
        insumo.setCategoria(normalizarTexto(request.getCategoria(), "Papelería"));
        insumo.setPrecio(valorDecimal(request.getPrecio(), 0));
        insumo.setProveedor(normalizarTexto(request.getProveedor()));
        insumo.setFoto(normalizarTexto(request.getFoto()));

        Optional<Insumo> existenteOpt = insumoRepository.findByNombreIgnoreCase(nombre);
        Insumo guardado;

        if (existenteOpt.isPresent()) {
            Insumo existente = existenteOpt.get();
            existente.setCantidad(existente.getCantidad() + insumo.getCantidad());
            if (insumo.getPrecio() > 0) {
                existente.setPrecio(insumo.getPrecio());
            }
            if (insumo.getMinimo() > 0) {
                existente.setMinimo(insumo.getMinimo());
            }
            if (!insumo.getProveedor().isBlank()) {
                existente.setProveedor(insumo.getProveedor());
            }
            if (!insumo.getUnidad().isBlank()) {
                existente.setUnidad(insumo.getUnidad());
            }
            if (!insumo.getCategoria().isBlank()) {
                existente.setCategoria(insumo.getCategoria());
            }
            if (!insumo.getFoto().isBlank()) {
                existente.setFoto(insumo.getFoto());
            }
            guardado = insumoRepository.save(existente);
        } else {
            guardado = insumoRepository.save(insumo);
        }

        sincronizarProductoPublico(guardado, Boolean.TRUE.equals(request.getPublicarEnTienda()));
        return guardado;
    }

    public Insumo actualizarInsumo(Integer id, InsumoRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("La solicitud del insumo no puede ser nula");
        }

        Insumo insumo = obtenerInsumo(id);
        insumo.setNombre(normalizarTexto(request.getNombre(), insumo.getNombre()));
        insumo.setCantidad(valorEntero(request.getCantidad(), insumo.getCantidad()));
        insumo.setMinimo(valorEntero(request.getMinimo(), insumo.getMinimo()));
        insumo.setUnidad(normalizarTexto(request.getUnidad(), insumo.getUnidad()));
        insumo.setCategoria(normalizarTexto(request.getCategoria(), insumo.getCategoria() != null ? insumo.getCategoria() : "Papelería"));
        insumo.setPrecio(valorDecimal(request.getPrecio(), insumo.getPrecio()));
        insumo.setProveedor(normalizarTexto(request.getProveedor(), insumo.getProveedor()));
        insumo.setFoto(normalizarTexto(request.getFoto(), insumo.getFoto()));

        Insumo guardado = insumoRepository.save(insumo);
        sincronizarProductoPublico(guardado, Boolean.TRUE.equals(request.getPublicarEnTienda()));
        return guardado;
    }

    public String eliminarInsumo(Integer id) {
        Insumo insumo = obtenerInsumo(id);
        insumoRepository.delete(insumo);
        return "Insumo eliminado correctamente";
    }

    private void sincronizarProductoPublico(Insumo insumo, boolean publicarEnTienda) {
        if (insumo == null) {
            return;
        }

        Optional<producto> existenteOpt = productoRepository.findByNombreIgnoreCase(insumo.getNombre());
        producto productoPublico = existenteOpt.orElseGet(producto::new);

        productoPublico.setNombre(insumo.getNombre());
        productoPublico.setStock(Math.max(insumo.getCantidad(), 0));
        productoPublico.setPrecio(insumo.getPrecio());
        productoPublico.setCategoria(insumo.getCategoria() != null && !insumo.getCategoria().isBlank()
                ? insumo.getCategoria()
                : "Papelería");
        productoPublico.setDescripcion("Disponible en stock: " + insumo.getCantidad() + " "
                + (insumo.getUnidad() != null ? insumo.getUnidad() : "unid")
                + (insumo.getProveedor() != null && !insumo.getProveedor().isBlank()
                ? ". Proveedor: " + insumo.getProveedor()
                : ""));
        productoPublico.setPublicado(publicarEnTienda && insumo.getCantidad() > 0);
        if (productoPublico.getFechaCreacion() == null) {
            productoPublico.setFechaCreacion(LocalDateTime.now());
        }

        if (publicarEnTienda || existenteOpt.isPresent()) {
            productoRepository.save(productoPublico);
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
