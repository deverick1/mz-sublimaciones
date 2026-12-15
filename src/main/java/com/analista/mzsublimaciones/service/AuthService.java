package com.analista.mzsublimaciones.service;

import com.analista.mzsublimaciones.dto.response.AuthResponse;
import com.analista.mzsublimaciones.dto.response.AuthSessionDto;
import com.analista.mzsublimaciones.dto.request.LoginRequest;
import com.analista.mzsublimaciones.dto.request.RegistroRequest;
import com.analista.mzsublimaciones.model.Cliente;
import com.analista.mzsublimaciones.model.Rol;
import com.analista.mzsublimaciones.model.Usuario;
import com.analista.mzsublimaciones.repository.ClienteRepository;
import com.analista.mzsublimaciones.repository.UsuarioRepository;
import com.analista.mzsublimaciones.config.TimeConfiguration;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Locale;

@Service
public class AuthService {

    private static final String EMAIL_REGEX = "^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$";
    private static final int MAX_INTENTOS_LOGIN = 5;

    private final UsuarioRepository usuarioRepository;
    private final ClienteRepository clienteRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuthenticationManager authenticationManager;
    private final Clock clock;

    @Autowired
    public AuthService(
            UsuarioRepository usuarioRepository,
            ClienteRepository clienteRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            AuthenticationManager authenticationManager,
            Clock clock
    ) {
        this.usuarioRepository = usuarioRepository;
        this.clienteRepository = clienteRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.authenticationManager = authenticationManager;
        this.clock = clock != null ? clock : Clock.system(TimeConfiguration.ZONA_BUENOS_AIRES);
    }

    public AuthService(
            UsuarioRepository usuarioRepository,
            ClienteRepository clienteRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            AuthenticationManager authenticationManager
    ) {
        this(
                usuarioRepository,
                clienteRepository,
                passwordEncoder,
                jwtService,
                authenticationManager,
                Clock.system(TimeConfiguration.ZONA_BUENOS_AIRES)
        );
    }

    @Transactional
    public AuthResponse registrar(RegistroRequest req) {
        if (req == null || req.nombre() == null || req.nombre().trim().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El nombre es obligatorio");
        }

        String email = req.email() == null ? "" : req.email().trim().toLowerCase(Locale.ROOT);
        if (email.isEmpty() || !email.matches(EMAIL_REGEX)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ingresá un email válido");
        }

        if (req.password() == null || req.password().length() < 6) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La contraseña debe tener al menos 6 caracteres");
        }

        if (usuarioRepository.existsByEmail(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El email ya está registrado");
        }

        String nombre = req.nombre().trim();
        String apellido = req.apellido() != null ? req.apellido().trim() : "";
        String telefono = req.telefono() != null ? req.telefono().trim() : "";

        Usuario usuario = new Usuario();
        usuario.setNombre(nombre);
        usuario.setEmail(email);
        usuario.setTelefono(telefono);
        usuario.setPassword(passwordEncoder.encode(req.password()));
        usuario.setRol(Rol.CLIENTE);
        usuario.setActivo(true);
        Usuario usuarioGuardado = usuarioRepository.save(usuario);

        reconciliarOVincularCliente(usuarioGuardado, nombre, apellido, telefono, email);

        String token = jwtService.generarToken(usuarioGuardado);
        return new AuthResponse(token, usuarioGuardado.getNombre(), usuarioGuardado.getRol().name());
    }

    @Transactional(noRollbackFor = ResponseStatusException.class)
    public AuthResponse login(LoginRequest req) {
        if (req == null || req.email() == null || req.password() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ingresá email y contraseña");
        }

        String email = req.email().trim().toLowerCase(Locale.ROOT);
        LocalDateTime ahora = LocalDateTime.now(clock);
        Usuario usuario = usuarioRepository.findByEmail(email).orElse(null);
        if (usuario != null && usuario.getBloqueoLoginHasta() != null) {
            if (usuario.getBloqueoLoginHasta().isAfter(ahora)) {
                throw new ResponseStatusException(
                        HttpStatus.TOO_MANY_REQUESTS,
                        "Por seguridad, los intentos están bloqueados temporalmente. Probá de nuevo en 15 minutos."
                );
            }
            usuario.setIntentosLoginFallidos(0);
            usuario.setBloqueoLoginHasta(null);
            usuarioRepository.save(usuario);
        }

        try {
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(email, req.password())
            );
        } catch (AuthenticationException ex) {
            registrarIntentoFallido(usuario, ahora);
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Email o contraseña incorrectos.");
        }

        if (usuario == null) {
            usuario = usuarioRepository.findByEmail(email)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Usuario no encontrado"));
        }

        if (usuario.getIntentosLoginFallidos() > 0 || usuario.getBloqueoLoginHasta() != null) {
            usuario.setIntentosLoginFallidos(0);
            usuario.setBloqueoLoginHasta(null);
            usuarioRepository.save(usuario);
        }
        if (usuario.isDebeCambiarClave()
                && (usuario.getClaveTemporalVence() == null || !usuario.getClaveTemporalVence().isAfter(ahora))) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "La clave temporal venció, pedí que te la blanqueen de nuevo."
            );
        }

        String token = jwtService.generarToken(usuario);
        return new AuthResponse(token, usuario.getNombre(), usuario.getRol().name(), usuario.isDebeCambiarClave());
    }

    @Transactional(readOnly = true)
    public AuthResponse emitirTokenTrasCambioClave(String emailAutenticado) {
        String email = emailAutenticado == null ? "" : emailAutenticado.trim().toLowerCase(Locale.ROOT);
        Usuario usuario = usuarioRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Se requiere iniciar sesión"));
        if (usuario.getRol() != Rol.CLIENTE || usuario.isDebeCambiarClave()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "La clave temporal todavía no fue actualizada.");
        }
        return new AuthResponse(
                jwtService.generarToken(usuario),
                usuario.getNombre(),
                usuario.getRol().name(),
                false
        );
    }

    private void registrarIntentoFallido(Usuario usuario, LocalDateTime ahora) {
        if (usuario != null && usuario.getId() != null) {
            usuarioRepository.incrementarIntentosLogin(
                    usuario.getId(),
                    MAX_INTENTOS_LOGIN,
                    ahora.plusMinutes(15)
            );
        }
    }

    public AuthSessionDto obtenerSesionActual(String emailAutenticado) {
        if (emailAutenticado == null || emailAutenticado.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Se requiere iniciar sesión");
        }
        String email = emailAutenticado.trim().toLowerCase(Locale.ROOT);
        Usuario usuario = usuarioRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Usuario no encontrado"));
        if (!usuario.isActivo()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "La cuenta se encuentra deshabilitada");
        }
        return new AuthSessionDto(
                usuario.getId(),
                usuario.getNombre(),
                usuario.getEmail(),
                usuario.getRol().name(),
                usuario.isActivo()
        );
    }

    private void reconciliarOVincularCliente(
            Usuario usuarioGuardado,
            String nombre,
            String apellido,
            String telefono,
            String email
    ) {
        Cliente cliente = clienteRepository.findByEmailIgnoreCase(email).orElse(null);
        if (cliente != null) {
            if (cliente.getUsuario() != null) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "El email ya está asociado a otro cliente");
            }
            cliente.setUsuario(usuarioGuardado);
            if (cliente.getNombre() == null || cliente.getNombre().isBlank()) {
                cliente.setNombre(nombre);
            }
            if ((cliente.getApellido() == null || cliente.getApellido().isBlank()) && !apellido.isBlank()) {
                cliente.setApellido(apellido);
            }
            if ((cliente.getTelefono() == null || cliente.getTelefono().isBlank()) && !telefono.isBlank()) {
                cliente.setTelefono(telefono);
            }
            clienteRepository.save(cliente);
            return;
        }

        Cliente nuevoCliente = new Cliente();
        nuevoCliente.setUsuario(usuarioGuardado);
        nuevoCliente.setNombre(nombre);
        nuevoCliente.setApellido(apellido);
        nuevoCliente.setTelefono(telefono);
        nuevoCliente.setDireccion("");
        nuevoCliente.setEmail(email);
        nuevoCliente.setFechaAlta(LocalDate.now());
        clienteRepository.save(nuevoCliente);
    }
}
