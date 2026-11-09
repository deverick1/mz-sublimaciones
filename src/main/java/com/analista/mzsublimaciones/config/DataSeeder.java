package com.analista.mzsublimaciones.config;

import com.analista.mzsublimaciones.Model.Rol;
import com.analista.mzsublimaciones.Model.Usuario;
import com.analista.mzsublimaciones.Repository.UsuarioRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
@Profile("!prod")
public class DataSeeder implements CommandLineRunner {

        private final UsuarioRepository usuarioRepository;
        private final PasswordEncoder passwordEncoder;

        public DataSeeder(
                        UsuarioRepository usuarioRepository,
                        PasswordEncoder passwordEncoder) {
                this.usuarioRepository = usuarioRepository;
                this.passwordEncoder = passwordEncoder;
        }

        @Override
        public void run(String... args) {

                // =========================================================
                // USUARIO ADMINISTRADOR INICIAL
                // =========================================================

                if (!usuarioRepository.existsByEmail("admin@mzsublimaciones.com")) {

                        Usuario admin = new Usuario();

                        admin.setNombre("Administrador");
                        admin.setEmail("admin@mzsublimaciones.com");
                        admin.setPassword(passwordEncoder.encode("Admin1234"));
                        admin.setRol(Rol.ADMIN);
                        admin.setActivo(true);

                        usuarioRepository.save(admin);

                        System.out.println("==============================================");
                        System.out.println(" ADMINISTRADOR INICIAL CREADO");
                        System.out.println(" Email: admin@mzsublimaciones.com");
                        System.out.println(" Password: Admin1234");
                        System.out.println(" Rol: ADMIN");
                        System.out.println("==============================================");
                }

                // =========================================================
                // USUARIO EMPLEADO INICIAL [SEG-01]
                // =========================================================
                if (!usuarioRepository.existsByEmail("empleado@mzsublimaciones.com")) {
                        Usuario empleado = new Usuario();
                        empleado.setNombre("Empleado Taller");
                        empleado.setEmail("empleado@mzsublimaciones.com");
                        empleado.setPassword(passwordEncoder.encode("Empleado1234"));
                        empleado.setRol(Rol.EMPLEADO);
                        empleado.setActivo(true);

                        usuarioRepository.save(empleado);

                        System.out.println("==============================================");
                        System.out.println(" EMPLEADO INICIAL CREADO");
                        System.out.println(" Email: empleado@mzsublimaciones.com");
                        System.out.println(" Password: Empleado1234");
                        System.out.println(" Rol: EMPLEADO");
                        System.out.println("==============================================");
                }

                // =========================================================
                // USUARIO CAJERO INICIAL [SEG-01]
                // =========================================================
                if (!usuarioRepository.existsByEmail("cajero@mzsublimaciones.com")) {
                        Usuario cajero = new Usuario();
                        cajero.setNombre("Cajero Mostrador");
                        cajero.setEmail("cajero@mzsublimaciones.com");
                        cajero.setPassword(passwordEncoder.encode("Cajero1234"));
                        cajero.setRol(Rol.CAJERO);
                        cajero.setActivo(true);

                        usuarioRepository.save(cajero);

                        System.out.println("==============================================");
                        System.out.println(" CAJERO INICIAL CREADO");
                        System.out.println(" Email: cajero@mzsublimaciones.com");
                        System.out.println(" Password: Cajero1234");
                        System.out.println(" Rol: CAJERO");
                        System.out.println("==============================================");
                }
        }
}