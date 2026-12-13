package com.analista.mzsublimaciones.config;

import com.analista.mzsublimaciones.model.Rol;
import com.analista.mzsublimaciones.model.Usuario;
import com.analista.mzsublimaciones.repository.UsuarioRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
@Profile("!prod")
public class DataSeeder implements CommandLineRunner {

        private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

        private final UsuarioRepository usuarioRepository;
        private final PasswordEncoder passwordEncoder;
        private final String adminSeedPassword;
        private final String empleadoSeedPassword;

        public DataSeeder(
                        UsuarioRepository usuarioRepository,
                        PasswordEncoder passwordEncoder,
                        @Value("${SEED_ADMIN_PASSWORD:Admin1234}") String adminSeedPassword,
                        @Value("${SEED_EMPLEADO_PASSWORD:Empleado1234}") String empleadoSeedPassword) {
                this.usuarioRepository = usuarioRepository;
                this.passwordEncoder = passwordEncoder;
                this.adminSeedPassword = adminSeedPassword;
                this.empleadoSeedPassword = empleadoSeedPassword;
        }

        @Override
        public void run(String... args) {

                // =========================================================
                // USUARIO ADMINISTRADOR INICIAL (solo perfiles != prod)
                // =========================================================

                if (!usuarioRepository.existsByEmail("admin@mzsublimaciones.com")) {

                        Usuario admin = new Usuario();

                        admin.setNombre("Administrador");
                        admin.setEmail("admin@mzsublimaciones.com");
                        admin.setPassword(passwordEncoder.encode(adminSeedPassword));
                        admin.setRol(Rol.ADMIN);
                        admin.setActivo(true);

                        usuarioRepository.save(admin);
                        log.info("Usuario inicial de desarrollo creado: admin@mzsublimaciones.com (rol ADMIN)");
                }

                // =========================================================
                // USUARIO EMPLEADO INICIAL [SEG-01] (solo perfiles != prod)
                // =========================================================
                if (!usuarioRepository.existsByEmail("empleado@mzsublimaciones.com")) {
                        Usuario empleado = new Usuario();
                        empleado.setNombre("Empleado Taller");
                        empleado.setEmail("empleado@mzsublimaciones.com");
                        empleado.setPassword(passwordEncoder.encode(empleadoSeedPassword));
                        empleado.setRol(Rol.EMPLEADO);
                        empleado.setActivo(true);

                        usuarioRepository.save(empleado);
                        log.info("Usuario inicial de desarrollo creado: empleado@mzsublimaciones.com (rol EMPLEADO)");
                }
        }
}