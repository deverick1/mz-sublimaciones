package com.analista.mzsublimaciones.Service;

import com.analista.mzsublimaciones.Dto.AuthResponse;
import com.analista.mzsublimaciones.Dto.LoginRequest;
import com.analista.mzsublimaciones.Dto.RegistroRequest;
import com.analista.mzsublimaciones.Model.Cliente;
import com.analista.mzsublimaciones.Model.Rol;
import com.analista.mzsublimaciones.Model.Usuario;
import com.analista.mzsublimaciones.Repository.ClienteRepository;
import com.analista.mzsublimaciones.Repository.UsuarioRepository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDate;

@Service
public class AuthService {

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private ClienteRepository clienteRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private AuthenticationManager authenticationManager;

    public AuthResponse registrar(RegistroRequest req) {

        // Verificar si el usuario ya existe
        if (usuarioRepository.existsByEmail(req.email())) {
            throw new RuntimeException("El email ya está registrado");
        }

        // =========================
        // CREAR USUARIO
        // =========================
        Usuario usuario = new Usuario();

        usuario.setNombre(req.nombre());
        usuario.setEmail(req.email());
        usuario.setPassword(passwordEncoder.encode(req.password()));
        usuario.setRol(Rol.CLIENTE);
        usuario.setActivo(true);

        usuarioRepository.save(usuario);

        // =========================
        // CREAR CLIENTE
        // =========================
        Cliente cliente = new Cliente();

        cliente.setNombre(req.nombre() != null ? req.nombre().trim() : "");
        cliente.setApellido(req.apellido() != null ? req.apellido().trim() : "");
        cliente.setTelefono(req.telefono() != null ? req.telefono().trim() : "");
        cliente.setDireccion("");
        cliente.setEmail(req.email() != null ? req.email().trim().toLowerCase() : "");
        cliente.setFechaAlta(LocalDate.now());

        clienteRepository.save(cliente);

        // =========================
        // GENERAR TOKEN
        // =========================
        String token = jwtService.generarToken(usuario);

        return new AuthResponse(
                token,
                usuario.getNombre(),
                usuario.getRol().name()
        );
    }

    public AuthResponse login(LoginRequest req) {

        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(
                        req.email(),
                        req.password()
                )
        );

        Usuario usuario = usuarioRepository.findByEmail(req.email())
                .orElseThrow(() ->
                        new RuntimeException("Usuario no encontrado")
                );

        String token = jwtService.generarToken(usuario);

        return new AuthResponse(
                token,
                usuario.getNombre(),
                usuario.getRol().name()
        );
    }
}