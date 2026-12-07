package com.analista.mzsublimaciones.Security;

import com.analista.mzsublimaciones.Model.Usuario;
import com.analista.mzsublimaciones.config.TimeConfiguration;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

public class UsuarioDetails implements UserDetails {

    private final Usuario usuario;
    private final Clock clock;

    public UsuarioDetails(Usuario usuario) {
        this(usuario, Clock.system(TimeConfiguration.ZONA_BUENOS_AIRES));
    }

    public UsuarioDetails(Usuario usuario, Clock clock) {
        this.usuario = usuario;
        this.clock = clock != null ? clock : Clock.system(TimeConfiguration.ZONA_BUENOS_AIRES);
    }

    public Usuario getUsuario() {
        return usuario;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        // Spring Security espera el prefijo "ROLE_" para usar hasRole() en la config
        return List.of(new SimpleGrantedAuthority("ROLE_" + usuario.getRol().name()));
    }

    @Override
    public String getPassword() {
        return usuario.getPassword();
    }

    @Override
    public String getUsername() {
        return usuario.getEmail();
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return usuario.getBloqueoLoginHasta() == null
                || !usuario.getBloqueoLoginHasta().isAfter(LocalDateTime.now(clock));
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return usuario.isActivo();
    }
}