package com.analista.mzsublimaciones.Model;



import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "usuarios")
public class Usuario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(nullable = false)
    private String password; // hasheada con BCrypt

    private String nombre;

    @Column(length = 30)
    private String telefono;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private Rol rol;

    private boolean activo = true;

    @Column(name = "token_version", nullable = false)
    private Long tokenVersion = 0L;

    @Column(name = "debe_cambiar_clave", nullable = false)
    private boolean debeCambiarClave = false;

    @Column(name = "clave_temporal_vence")
    private LocalDateTime claveTemporalVence;

    @Column(name = "intentos_login_fallidos", nullable = false)
    private int intentosLoginFallidos = 0;

    @Column(name = "bloqueo_login_hasta")
    private LocalDateTime bloqueoLoginHasta;

    public Usuario() {
    }

    public Usuario(String nombre, String email, String password, Rol rol) {
        this.nombre = nombre;
        this.email = email;
        this.password = password;
        this.rol = rol;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

    public String getTelefono() {
        return telefono;
    }

    public void setTelefono(String telefono) {
        this.telefono = telefono;
    }

    public Rol getRol() {
        return rol;
    }

    public void setRol(Rol rol) {
        this.rol = rol;
    }

    public boolean isActivo() {
        return activo;
    }

    public void setActivo(boolean activo) {
        this.activo = activo;
    }

    public Long getTokenVersion() {
        return tokenVersion;
    }

    public void setTokenVersion(Long tokenVersion) {
        this.tokenVersion = tokenVersion;
    }

    public boolean isDebeCambiarClave() {
        return debeCambiarClave;
    }

    public void setDebeCambiarClave(boolean debeCambiarClave) {
        this.debeCambiarClave = debeCambiarClave;
    }

    public LocalDateTime getClaveTemporalVence() {
        return claveTemporalVence;
    }

    public void setClaveTemporalVence(LocalDateTime claveTemporalVence) {
        this.claveTemporalVence = claveTemporalVence;
    }

    public int getIntentosLoginFallidos() {
        return intentosLoginFallidos;
    }

    public void setIntentosLoginFallidos(int intentosLoginFallidos) {
        this.intentosLoginFallidos = intentosLoginFallidos;
    }

    public LocalDateTime getBloqueoLoginHasta() {
        return bloqueoLoginHasta;
    }

    public void setBloqueoLoginHasta(LocalDateTime bloqueoLoginHasta) {
        this.bloqueoLoginHasta = bloqueoLoginHasta;
    }
}