package com.analista.mzsublimaciones.Service;

import com.analista.mzsublimaciones.Model.Insumo;
import com.analista.mzsublimaciones.Model.producto;
import com.analista.mzsublimaciones.Repository.InsumoRepository;
import com.analista.mzsublimaciones.Repository.ProductoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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

    @Transactional
    public Insumo guardarInsumo(InsumoRequest request) {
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
            // Compatibilidad para requests legados o pruebas unitarias
            personalizable = true;
        } else if (!personalizable && !basico && !disenoListo && !remera && !taza) {
            throw new IllegalArgumentException("Debe seleccionar al menos una etiqueta para el producto");
        }

        Insumo insumo = new Insumo();
        insumo.setNombre(nombre);
        insumo.setCantidad(valorEntero(request.getCantidad(), 0));
        insumo.setMinimo(valorEntero(request.getMinimo(), 0));
        insumo.setUnidad(normalizarTexto(request.getUnidad()));
        insumo.setCategoria(normalizarTexto(request.getCategoria(), "Papelería"));
        insumo.setPersonalizable(personalizable);
        insumo.setBasico(basico);
        insumo.setDisenoListo(disenoListo);
        insumo.setRemera(remera);
        insumo.setTaza(taza);
        insumo.setPrecio(valorDecimal(request.getPrecio(), 0));
        insumo.setProveedor(normalizarTexto(request.getProveedor()));
        insumo.setFoto(normalizarTexto(request.getFoto()));
        if (request.getFotosPorColor() != null && !request.getFotosPorColor().isEmpty()) {
            insumo.getFotosPorColor().putAll(request.getFotosPorColor());
        }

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
            if (request.getFotosPorColor() != null && !request.getFotosPorColor().isEmpty()) {
                existente.getFotosPorColor().putAll(request.getFotosPorColor());
            }
            if (request.getPersonalizable() != null || request.getBasico() != null || request.getDisenoListo() != null
                    || request.getRemera() != null || request.getTaza() != null) {
                existente.setPersonalizable(personalizable);
                existente.setBasico(basico);
                existente.setDisenoListo(disenoListo);
                existente.setRemera(remera);
                existente.setTaza(taza);
            }
            guardado = insumoRepository.save(existente);
        } else {
            guardado = insumoRepository.save(insumo);
        }

        sincronizarProductoPublico(guardado, request.getPublicarEnTienda());
        return guardado;
    }

    @Transactional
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

        if (request.getPersonalizable() != null || request.getBasico() != null || request.getDisenoListo() != null
                || request.getRemera() != null || request.getTaza() != null) {
            boolean personalizable = Boolean.TRUE.equals(request.getPersonalizable());
            boolean basico = Boolean.TRUE.equals(request.getBasico());
            boolean disenoListo = Boolean.TRUE.equals(request.getDisenoListo());
            boolean remera = request.getRemera() != null ? Boolean.TRUE.equals(request.getRemera()) : insumo.isRemera();
            boolean taza = request.getTaza() != null ? Boolean.TRUE.equals(request.getTaza()) : insumo.isTaza();
            if (!personalizable && !basico && !disenoListo && !remera && !taza) {
                throw new IllegalArgumentException("Debe seleccionar al menos una etiqueta para el producto");
            }
            insumo.setPersonalizable(personalizable);
            insumo.setBasico(basico);
            insumo.setDisenoListo(disenoListo);
            insumo.setRemera(remera);
            insumo.setTaza(taza);
        }

        insumo.setPrecio(valorDecimal(request.getPrecio(), insumo.getPrecio()));
        insumo.setProveedor(normalizarTexto(request.getProveedor(), insumo.getProveedor()));
        insumo.setFoto(normalizarTexto(request.getFoto(), insumo.getFoto()));
        if (request.getFotosPorColor() != null) {
            insumo.getFotosPorColor().clear();
            insumo.getFotosPorColor().putAll(request.getFotosPorColor());
        }

        Insumo guardado = insumoRepository.save(insumo);
        sincronizarProductoPublico(guardado, request.getPublicarEnTienda());
        return guardado;
    }

    public String eliminarInsumo(Integer id) {
        Insumo insumo = obtenerInsumo(id);

        // Buscar y eliminar el producto espejo del catálogo público
        Optional<producto> existenteOpt = productoRepository.findByNombreIgnoreCase(insumo.getNombre());
        existenteOpt.ifPresent(productoRepository::delete);

        insumoRepository.delete(insumo);
        return "Insumo eliminado correctamente";
    }

    /**
     * Mantiene mirrors {@link producto} (catálogo público) a partir del {@link Insumo}.
     */
    private void sincronizarProductoPublico(Insumo insumo, Boolean publicarEnTienda) {
        if (insumo == null) {
            return;
        }

        Optional<producto> existenteOpt = productoRepository.findByNombreIgnoreCase(insumo.getNombre());

        // Sin producto previo y sin pedido explícito de publicación no hay nada que crear.
        if (existenteOpt.isEmpty() && !Boolean.TRUE.equals(publicarEnTienda)) {
            return;
        }

        producto productoPublico = existenteOpt.orElseGet(producto::new);

        productoPublico.setNombre(insumo.getNombre());
        productoPublico.setStock(Math.max(insumo.getCantidad(), 0));
        productoPublico.setPrecio(insumo.getPrecio());
        productoPublico.setCategoria(insumo.getCategoria() != null && !insumo.getCategoria().isBlank()
                ? insumo.getCategoria()
                : "Papelería");
        productoPublico.setPersonalizable(insumo.isPersonalizable());
        productoPublico.setBasico(insumo.isBasico());
        productoPublico.setDisenoListo(insumo.isDisenoListo());
        productoPublico.setRemera(insumo.isRemera());
        productoPublico.setTaza(insumo.isTaza());
        productoPublico.setDescripcion(armarDescripcionPublica(insumo));
        productoPublico.setFoto(insumo.getFoto() != null ? insumo.getFoto() : "");
        productoPublico.getFotosPorColor().clear();
        if (insumo.getFotosPorColor() != null && !insumo.getFotosPorColor().isEmpty()) {
            productoPublico.getFotosPorColor().putAll(insumo.getFotosPorColor());
        }

        if (publicarEnTienda != null) {
            productoPublico.setPublicado(publicarEnTienda && insumo.getCantidad() > 0);
        }

        productoRepository.save(productoPublico);
    }

    private String armarDescripcionPublica(Insumo insumo) {
        String unidad = insumo.getUnidad() != null && !insumo.getUnidad().isBlank()
                ? insumo.getUnidad()
                : "unid";

        String descripcion = "Disponible en stock: " + insumo.getCantidad() + " " + unidad;

        if (insumo.getProveedor() != null && !insumo.getProveedor().isBlank()) {
            descripcion += ". Proveedor: " + insumo.getProveedor();
        }

        return descripcion;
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
