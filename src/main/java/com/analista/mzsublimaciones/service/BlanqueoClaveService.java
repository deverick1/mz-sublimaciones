package com.analista.mzsublimaciones.service;

import com.analista.mzsublimaciones.model.BlanqueoClaveAuditoria;
import com.analista.mzsublimaciones.model.Cliente;
import com.analista.mzsublimaciones.model.Rol;
import com.analista.mzsublimaciones.model.Usuario;
import com.analista.mzsublimaciones.repository.BlanqueoClaveAuditoriaRepository;
import com.analista.mzsublimaciones.repository.ClienteRepository;
import com.analista.mzsublimaciones.repository.UsuarioRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Locale;

@Service
public class BlanqueoClaveService {

    private static final int MIN_PASSWORD_LENGTH = 8;
    private static final int HORAS_VIGENCIA_TEMPORAL = 24;

    private final ClienteRepository clienteRepository;
    private final UsuarioRepository usuarioRepository;
    private final BlanqueoClaveAuditoriaRepository auditoriaRepository;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    public BlanqueoClaveService(
            ClienteRepository clienteRepository,
            UsuarioRepository usuarioRepository,
            BlanqueoClaveAuditoriaRepository auditoriaRepository,
            PasswordEncoder passwordEncoder,
            Clock clock
    ) {
        this.clienteRepository = clienteRepository;
        this.usuarioRepository = usuarioRepository;
        this.auditoriaRepository = auditoriaRepository;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
    }

    @Transactional
    public void blanquearClave(Integer clienteId, String adminEmail) {
        Usuario administrador = usuarioRepository.findByEmail(normalizarEmail(adminEmail))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Solo ADMIN puede blanquear claves"));
        if (administrador.getRol() != Rol.ADMIN) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Solo ADMIN puede blanquear claves");
        }

        Cliente cliente = clienteRepository.findById(clienteId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Cliente no encontrado"));
        Usuario usuario = cliente.getUsuario();
        if (usuario == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El cliente no tiene una cuenta registrada");
        }
        if (usuario.getRol() != Rol.CLIENTE) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Solo se puede blanquear la clave de un CLIENTE");
        }

        String claveTemporal = normalizarEmail(usuario.getEmail());
        if (claveTemporal.isBlank()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El cliente no tiene un correo válido");
        }

        LocalDateTime ahora = LocalDateTime.now(clock);
        usuario.setPassword(passwordEncoder.encode(claveTemporal));
        usuario.setDebeCambiarClave(true);
        usuario.setClaveTemporalVence(ahora.plusHours(HORAS_VIGENCIA_TEMPORAL));
        usuario.setTokenVersion((usuario.getTokenVersion() == null ? 0L : usuario.getTokenVersion()) + 1L);
        usuario.setIntentosLoginFallidos(0);
        usuario.setBloqueoLoginHasta(null);
        usuarioRepository.save(usuario);
        auditoriaRepository.save(new BlanqueoClaveAuditoria(administrador, usuario, ahora));
    }

    @Transactional
    public void cambiarClaveTemporal(String email, String nueva, String confirmar) {
        Usuario usuario = usuarioRepository.findByEmail(normalizarEmail(email))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Se requiere iniciar sesión"));
        if (usuario.getRol() != Rol.CLIENTE) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Solo un cliente puede cambiar esta clave temporal");
        }

        LocalDateTime ahora = LocalDateTime.now(clock);
        if (!usuario.isDebeCambiarClave()
                || usuario.getClaveTemporalVence() == null
                || !usuario.getClaveTemporalVence().isAfter(ahora)) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "La clave temporal venció, pedí que te la blanqueen de nuevo."
            );
        }
        if (nueva == null || confirmar == null || nueva.isBlank() || confirmar.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Completá la clave nueva y su confirmación.");
        }
        if (nueva.length() < MIN_PASSWORD_LENGTH) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La nueva contraseña debe tener al menos 8 caracteres.");
        }
        if (!nueva.equals(confirmar)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Las contraseñas nuevas no coinciden.");
        }

        String correoNormalizado = normalizarEmail(usuario.getEmail());
        if (nueva.trim().equalsIgnoreCase(correoNormalizado)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La nueva contraseña no puede ser el correo.");
        }
        if (passwordEncoder.matches(nueva, usuario.getPassword())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La nueva contraseña debe ser distinta a la anterior.");
        }

        usuario.setPassword(passwordEncoder.encode(nueva));
        usuario.setDebeCambiarClave(false);
        usuario.setClaveTemporalVence(null);
        usuario.setTokenVersion((usuario.getTokenVersion() == null ? 0L : usuario.getTokenVersion()) + 1L);
        usuario.setIntentosLoginFallidos(0);
        usuario.setBloqueoLoginHasta(null);
        usuarioRepository.save(usuario);
    }

    private String normalizarEmail(String email) {
        return email == null ? "" : email.replaceAll("\\s+", "").toLowerCase(Locale.ROOT);
    }
}
