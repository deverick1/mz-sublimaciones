package com.analista.mzsublimaciones.controller;

import com.analista.mzsublimaciones.dto.request.CambiarPasswordRequest;
import com.analista.mzsublimaciones.model.Cliente;
import com.analista.mzsublimaciones.model.Pedido;
import com.analista.mzsublimaciones.model.Rol;
import com.analista.mzsublimaciones.model.Usuario;
import com.analista.mzsublimaciones.repository.BlanqueoClaveAuditoriaRepository;
import com.analista.mzsublimaciones.repository.ClienteRepository;
import com.analista.mzsublimaciones.repository.PedidoRepository;
import com.analista.mzsublimaciones.repository.UsuarioRepository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/cliente")
@CrossOrigin(origins = "*")
public class ClientePerfilController {

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private ClienteRepository clienteRepository;

    @Autowired
    private PedidoRepository pedidoRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired(required = false)
    private BlanqueoClaveAuditoriaRepository blanqueoClaveAuditoriaRepository;


    // =========================================================
    // OBTENER DATOS DEL CLIENTE
    // =========================================================

    @GetMapping("/datos")
    public ResponseEntity<?> obtenerDatos(Authentication authentication) {

        if (authentication == null || authentication.getName() == null) {
            return ResponseEntity.status(401)
                    .body(Map.of("error", "No hay un usuario autenticado"));
        }

        String email = authentication.getName();

        Usuario usuario = usuarioRepository.findByEmail(email)
                .orElse(null);

        if (usuario == null) {
            return ResponseEntity.status(404)
                    .body(Map.of("error", "Usuario no encontrado"));
        }

        if (usuario.getRol() != Rol.CLIENTE) {
            return ResponseEntity.status(403)
                    .body(Map.of("error", "El usuario no es un cliente"));
        }

        Cliente cliente = obtenerOCrearCliente(usuario);

        return ResponseEntity.ok(cliente);
    }


    // =========================================================
    // ACTUALIZAR DATOS
    // =========================================================

    @PutMapping("/datos")
    public ResponseEntity<?> actualizarDatos(
            @RequestBody Cliente datosActualizados,
            Authentication authentication) {

        if (authentication == null || authentication.getName() == null) {
            return ResponseEntity.status(401)
                    .body(Map.of("error", "No hay un usuario autenticado"));
        }

        String email = authentication.getName();

        Usuario usuario = usuarioRepository.findByEmail(email)
                .orElse(null);

        if (usuario == null) {
            return ResponseEntity.status(404)
                    .body(Map.of("error", "Usuario no encontrado"));
        }

        if (usuario.getRol() != Rol.CLIENTE) {
            return ResponseEntity.status(403)
                    .body(Map.of("error", "El usuario no es un cliente"));
        }

        Cliente cliente = obtenerOCrearCliente(usuario);

        if (datosActualizados.getNombre() != null) {
            cliente.setNombre(datosActualizados.getNombre());
        }

        if (datosActualizados.getApellido() != null) {
            cliente.setApellido(datosActualizados.getApellido());
        }

        if (datosActualizados.getTelefono() != null) {
            cliente.setTelefono(datosActualizados.getTelefono());
        }

        if (datosActualizados.getDireccion() != null) {
            cliente.setDireccion(datosActualizados.getDireccion());
        }

        Cliente guardado = clienteRepository.save(cliente);

        if (datosActualizados.getNombre() != null &&
                !datosActualizados.getNombre().isBlank()) {

            usuario.setNombre(datosActualizados.getNombre());
            usuarioRepository.save(usuario);
        }

        return ResponseEntity.ok(guardado);
    }


    // =========================================================
    // OBTENER PEDIDOS
    // =========================================================

    @GetMapping("/pedidos")
    public ResponseEntity<?> obtenerPedidos(Authentication authentication) {

        if (authentication == null || authentication.getName() == null) {
            return ResponseEntity.status(401)
                    .body(Map.of("error", "No hay un usuario autenticado"));
        }

        String email = authentication.getName();

        Usuario usuario = usuarioRepository.findByEmail(email)
                .orElse(null);

        if (usuario == null) {
            return ResponseEntity.status(404)
                    .body(Map.of("error", "Usuario no encontrado"));
        }

        if (usuario.getRol() != Rol.CLIENTE) {
            return ResponseEntity.status(403)
                    .body(Map.of("error", "El usuario no es un cliente"));
        }

        Cliente cliente = obtenerOCrearCliente(usuario);

        List<Pedido> pedidos =
                pedidoRepository.findByClienteIdAndEstadoNotOrderByIdDesc(cliente.getId(), "pendiente_pago");

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(pedidos);
    }


    // =========================================================
    // CAMBIAR CONTRASEÑA
    // =========================================================

    @PutMapping("/password")
    public ResponseEntity<?> cambiarPassword(
            @RequestBody CambiarPasswordRequest request,
            Authentication authentication) {

        if (authentication == null || authentication.getName() == null) {
            return ResponseEntity.status(401)
                    .body(Map.of(
                            "error",
                            "No hay un usuario autenticado"
                    ));
        }

        if (request == null ||
                request.actual() == null ||
                request.nueva() == null) {

            return ResponseEntity.badRequest()
                    .body(Map.of(
                            "error",
                            "Completá todos los campos"
                    ));
        }

        if (request.actual().isBlank() ||
                request.nueva().isBlank()) {

            return ResponseEntity.badRequest()
                    .body(Map.of(
                            "error",
                            "Completá todos los campos"
                    ));
        }

        if (request.nueva().length() < 6) {

            return ResponseEntity.badRequest()
                    .body(Map.of(
                            "error",
                            "La nueva contraseña debe tener al menos 6 caracteres"
                    ));
        }

        if (request.actual().equals(request.nueva())) {

            return ResponseEntity.badRequest()
                    .body(Map.of(
                            "error",
                            "La nueva contraseña debe ser diferente a la actual"
                    ));
        }

        String email = authentication.getName();

        Usuario usuario = usuarioRepository.findByEmail(email)
                .orElse(null);

        if (usuario == null) {
            return ResponseEntity.status(404)
                    .body(Map.of(
                            "error",
                            "Usuario no encontrado"
                    ));
        }

        if (usuario.getRol() != Rol.CLIENTE) {
            return ResponseEntity.status(403)
                    .body(Map.of(
                            "error",
                            "El usuario no es un cliente"
                    ));
        }

        // Verificar contraseña actual
        if (!passwordEncoder.matches(
                request.actual(),
                usuario.getPassword()
        )) {

            return ResponseEntity.status(400)
                    .body(Map.of(
                            "error",
                            "La contraseña actual es incorrecta"
                    ));
        }

        // Encriptar y guardar nueva contraseña
        usuario.setPassword(
                passwordEncoder.encode(request.nueva())
        );

        usuarioRepository.save(usuario);

        return ResponseEntity.ok(
                Map.of(
                        "mensaje",
                        "Contraseña actualizada correctamente"
                )
        );
    }


    // =========================================================
    // ELIMINAR CUENTA
    // =========================================================

    @DeleteMapping("/cuenta")
    @Transactional
    public ResponseEntity<?> eliminarCuenta(
            Authentication authentication) {

        if (authentication == null || authentication.getName() == null) {
            return ResponseEntity.status(401)
                    .body(Map.of(
                            "error",
                            "No hay un usuario autenticado"
                    ));
        }

        String email = authentication.getName();

        Usuario usuario = usuarioRepository.findByEmail(email)
                .orElse(null);

        if (usuario == null) {
            return ResponseEntity.status(404)
                    .body(Map.of(
                            "error",
                            "Usuario no encontrado"
                    ));
        }

        if (usuario.getRol() != Rol.CLIENTE) {
            return ResponseEntity.status(403)
                    .body(Map.of(
                            "error",
                            "La cuenta no puede eliminarse desde este perfil"
                    ));
        }

        Cliente cliente = clienteRepository.findByUsuarioId(usuario.getId())
                .or(() -> clienteRepository.findByEmailIgnoreCase(email))
                .orElse(null);

        /*
         * Los pedidos se conservan.
         * Simplemente se desvinculan del cliente.
         */
        if (cliente != null) {

            List<Pedido> pedidos =
                    pedidoRepository.findByClienteIdAndEstadoNot(cliente.getId(), "pendiente_pago");

            for (Pedido pedido : pedidos) {
                pedido.setCliente(null);
                pedidoRepository.save(pedido);
            }

            clienteRepository.delete(cliente);
        }

        // Desvincular registros de auditoría de blanqueo antes de eliminar el usuario
        if (blanqueoClaveAuditoriaRepository != null) {
            blanqueoClaveAuditoriaRepository.desvincularCliente(usuario.getId());
        }

        // Finalmente eliminamos el usuario
        usuarioRepository.deleteById(usuario.getId());

        return ResponseEntity.ok(
                Map.of(
                        "mensaje",
                        "Cuenta eliminada correctamente"
                )
        );
    }


    // =========================================================
    // BUSCAR O CREAR CLIENTE
    // =========================================================

    private Cliente obtenerOCrearCliente(Usuario usuario) {
        return clienteRepository.findByUsuarioId(usuario.getId())
                .or(() -> clienteRepository.findByEmailIgnoreCase(usuario.getEmail())
                        .map(existente -> {
                            if (existente.getUsuario() == null) {
                                existente.setUsuario(usuario);
                                return clienteRepository.save(existente);
                            }
                            return existente;
                        }))
                .orElseGet(() -> {
                    Cliente nuevoCliente = new Cliente();
                    nuevoCliente.setUsuario(usuario);
                    nuevoCliente.setNombre(usuario.getNombre() != null ? usuario.getNombre() : "");
                    nuevoCliente.setApellido("");
                    nuevoCliente.setTelefono(usuario.getTelefono() != null ? usuario.getTelefono() : "");
                    nuevoCliente.setDireccion("");
                    nuevoCliente.setEmail(usuario.getEmail());
                    nuevoCliente.setFechaAlta(LocalDate.now());
                    return clienteRepository.save(nuevoCliente);
                });
    }
}