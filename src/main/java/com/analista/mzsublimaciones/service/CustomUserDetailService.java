package com.analista.mzsublimaciones.service;

import com.analista.mzsublimaciones.model.Usuario;
import com.analista.mzsublimaciones.repository.UsuarioRepository;
import com.analista.mzsublimaciones.config.UsuarioDetails;
import com.analista.mzsublimaciones.config.TimeConfiguration;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.time.Clock;

@Service
public class CustomUserDetailService implements UserDetailsService {

    @Autowired
    private UsuarioRepository usuarioRepository;

    private final Clock clock;

    @Autowired
    public CustomUserDetailService(UsuarioRepository usuarioRepository, Clock clock) {
        this.usuarioRepository = usuarioRepository;
        this.clock = clock != null ? clock : Clock.system(TimeConfiguration.ZONA_BUENOS_AIRES);
    }

    public CustomUserDetailService() {
        this.clock = Clock.system(TimeConfiguration.ZONA_BUENOS_AIRES);
    }

    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        Usuario usuario = usuarioRepository.findByEmail(email)
                .orElseThrow(() -> new UsernameNotFoundException("Usuario no encontrado"));
        return new UsuarioDetails(usuario, clock);
    }
}