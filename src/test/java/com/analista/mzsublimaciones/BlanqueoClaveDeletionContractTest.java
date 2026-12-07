package com.analista.mzsublimaciones;

import com.analista.mzsublimaciones.Model.BlanqueoClaveAuditoria;
import com.analista.mzsublimaciones.Model.Cliente;
import com.analista.mzsublimaciones.Model.Rol;
import com.analista.mzsublimaciones.Model.Usuario;
import com.analista.mzsublimaciones.Repository.BlanqueoClaveAuditoriaRepository;
import com.analista.mzsublimaciones.Repository.ClienteRepository;
import com.analista.mzsublimaciones.Repository.UsuarioRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class BlanqueoClaveDeletionContractTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private ClienteRepository clienteRepository;

    @Autowired
    private BlanqueoClaveAuditoriaRepository auditoriaRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    @DisplayName("Contrato blanqueo y baja: ADMIN blanquea clave, EMPLEADO recibe 403 y el cliente puede eliminar su cuenta")
    void shouldAllowAdminResetAndPreserveAuditWithNullFk_whenClientDeletesAccount() throws Exception {
        // ARRANGE
        Usuario admin = new Usuario("Admin Test", "admin-reset@mz.test", passwordEncoder.encode("Admin123!"), Rol.ADMIN);
        admin = usuarioRepository.saveAndFlush(admin);

        Usuario clienteUser = new Usuario("Cliente Test", "cliente-reset@mz.test", passwordEncoder.encode("Vieja123!"), Rol.CLIENTE);
        clienteUser = usuarioRepository.saveAndFlush(clienteUser);
        Long clienteUserId = clienteUser.getId();

        Cliente cliente = new Cliente();
        cliente.setUsuario(clienteUser);
        cliente.setNombre("Cliente");
        cliente.setApellido("Test");
        cliente.setEmail("cliente-reset@mz.test");
        cliente.setTelefono("3624000000");
        cliente.setDireccion("");
        cliente.setFechaAlta(LocalDate.now());
        cliente = clienteRepository.saveAndFlush(cliente);

        // ACT & ASSERT: EMPLEADO no puede blanquear
        mockMvc.perform(post("/api/admin/clientes/{id}/blanquear-clave", cliente.getId())
                        .with(user("emp@mz.test").roles("EMPLEADO")))
                .andExpect(status().isForbidden());

        // ACT & ASSERT: ADMIN blanquea correctamente
        mockMvc.perform(post("/api/admin/clientes/{id}/blanquear-clave", cliente.getId())
                        .with(user("admin-reset@mz.test").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mensaje").exists());

        Usuario blanqueado = usuarioRepository.findById(clienteUserId).orElseThrow();
        assertTrue(blanqueado.isDebeCambiarClave());
        assertTrue(passwordEncoder.matches("cliente-reset@mz.test", blanqueado.getPassword()));

        // ACT & ASSERT: cliente elimina su cuenta y la auditoría queda con cliente = null (ON DELETE SET NULL)
        mockMvc.perform(delete("/api/cliente/cuenta")
                        .with(user("cliente-reset@mz.test").roles("CLIENTE")))
                .andExpect(status().isOk());

        usuarioRepository.flush();
        Long expectedAdminId = admin.getId();
        List<BlanqueoClaveAuditoria> auditorias = auditoriaRepository.findAll();
        BlanqueoClaveAuditoria registro = auditorias.stream()
                .filter(a -> a.getAdmin() != null && adminIdEquals(a, clienteUserId, expectedAdminId))
                .findFirst()
                .orElse(null);
        assertTrue(registro != null, "La fila de auditoría debe preservarse tras eliminar la cuenta del cliente");
        assertNull(registro.getCliente());
        assertEquals(expectedAdminId, registro.getAdmin().getId());
    }

    private boolean adminIdEquals(BlanqueoClaveAuditoria a, Long deletedClienteUserId, Long expectedAdminId) {
        return a.getAdmin().getId().equals(expectedAdminId)
                && (a.getCliente() == null || a.getCliente().getId().equals(deletedClienteUserId));
    }
}
