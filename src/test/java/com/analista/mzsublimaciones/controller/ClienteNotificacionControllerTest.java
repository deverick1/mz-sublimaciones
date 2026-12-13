package com.analista.mzsublimaciones.controller;

import com.analista.mzsublimaciones.dto.request.CambiarEstadoTallerRequest;
import com.analista.mzsublimaciones.model.Cliente;
import com.analista.mzsublimaciones.model.EstadoPedidoV3;
import com.analista.mzsublimaciones.model.NotificacionCliente;
import com.analista.mzsublimaciones.model.Pedido;
import com.analista.mzsublimaciones.model.Rol;
import com.analista.mzsublimaciones.model.Usuario;
import com.analista.mzsublimaciones.repository.ClienteRepository;
import com.analista.mzsublimaciones.repository.NotificacionClienteRepository;
import com.analista.mzsublimaciones.repository.PedidoRepository;
import com.analista.mzsublimaciones.repository.UsuarioRepository;
import com.analista.mzsublimaciones.service.JwtService;
import com.analista.mzsublimaciones.service.PedidoService;
import com.analista.mzsublimaciones.service.TallerPedidoService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ClienteNotificacionControllerTest {

    private static final Path NOTIF_JS_PATH =
            Path.of("src/main/resources/static/js/modulos/notificaciones-cliente.js").toAbsolutePath();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private ClienteRepository clienteRepository;

    @Autowired
    private PedidoRepository pedidoRepository;

    @Autowired
    private NotificacionClienteRepository notificacionRepository;

    @Autowired
    private PedidoService pedidoService;

    @Autowired
    private TallerPedidoService tallerPedidoService;

    @Autowired
    private JwtService jwtService;

    @Test
    @DisplayName("E2E Seguridad y flujo: genera aviso solo en cambio real, lo ve únicamente el dueño y permite marcarlo como leído")
    void shouldNotifyOnlyOwnerOnRealStateChangeAndAllowMarkAsRead_whenOrderProgresses() throws Exception {
        // ARRANGE
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        Usuario dueno = persistirUsuario("dueno-" + suffix + "@mz.com", Rol.CLIENTE);
        Usuario otroCliente = persistirUsuario("otro-" + suffix + "@mz.com", Rol.CLIENTE);
        Usuario operador = persistirUsuario("taller-" + suffix + "@mz.com", Rol.EMPLEADO);

        Cliente clienteDueno = new Cliente();
        clienteDueno.setUsuario(dueno);
        clienteDueno.setNombre("Ana");
        clienteDueno.setApellido("Gómez");
        clienteDueno.setEmail(dueno.getEmail());
        clienteDueno.setFechaAlta(LocalDate.now());
        clienteDueno = clienteRepository.save(clienteDueno);

        Pedido pedido = new Pedido();
        pedido.setCodigo("MZ-NOTIF-" + suffix.toUpperCase());
        pedido.setCliente(clienteDueno);
        pedido.setDetalle("Remera personalizada");
        pedido.setCantidad(1);
        pedido.setMonto(15000.0);
        pedido.setTotalDecimal(new BigDecimal("15000.00"));
        pedido.setMontoPagado(new BigDecimal("7500.00"));
        pedido.setSaldoPendiente(new BigDecimal("7500.00"));
        pedido.setSaldoRestante(7500.0);
        pedido.setEstado("confirmado");
        pedido.setEstadoV3(EstadoPedidoV3.CONFIRMADO);
        pedido = pedidoRepository.save(pedido);

        String tokenDueno = jwtService.generarToken(dueno);
        String tokenOtro = jwtService.generarToken(otroCliente);

        // ACT 1: guardar el mismo estado NO debe generar notificación
        pedidoService.cambiarEstado(pedido.getId(), "confirmado");
        assertEquals(0L, notificacionRepository.countByUsuarioIdAndLeidaFalse(dueno.getId()));

        // ACT 2: avanzar al siguiente estado real (CONFIRMADO -> EN_PRODUCCION)
        tallerPedidoService.avanzarEstado(
                pedido.getId(),
                new CambiarEstadoTallerRequest(EstadoPedidoV3.EN_PRODUCCION, null),
                operador.getEmail()
        );

        // ASSERT: el dueño ve 1 notificación con número de pedido y nuevo estado
        mockMvc.perform(get("/api/cliente/notificaciones")
                        .header("Authorization", "Bearer " + tokenDueno))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.noLeidas").value(1))
                .andExpect(jsonPath("$.notificaciones", hasSize(1)))
                .andExpect(jsonPath("$.notificaciones[0].numeroPedido").value("#" + pedido.getCodigo()))
                .andExpect(jsonPath("$.notificaciones[0].estadoNuevo").value("EN_PRODUCCION"))
                .andExpect(jsonPath("$.notificaciones[0].estadoNuevoEtiqueta").value("En producción"))
                .andExpect(jsonPath("$.notificaciones[0].leida").value(false));

        // ASSERT: otro cliente NO ve el aviso y recibe 404 si intenta marcarlo como leído
        List<NotificacionCliente> creadas = notificacionRepository
                .findTop20ByUsuarioIdOrderByFechaCreacionDescIdDesc(dueno.getId());
        assertEquals(1, creadas.size());
        Long notifId = creadas.get(0).getId();

        mockMvc.perform(get("/api/cliente/notificaciones")
                        .header("Authorization", "Bearer " + tokenOtro))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.noLeidas").value(0))
                .andExpect(jsonPath("$.notificaciones", hasSize(0)));

        mockMvc.perform(patch("/api/cliente/notificaciones/{id}/leer", notifId)
                        .header("Authorization", "Bearer " + tokenOtro))
                .andExpect(status().isNotFound());

        // ASSERT: usuario sin autenticación recibe 401
        mockMvc.perform(get("/api/cliente/notificaciones"))
                .andExpect(status().isUnauthorized());

        // ACT 3: el dueño marca la notificación como leída
        mockMvc.perform(patch("/api/cliente/notificaciones/{id}/leer", notifId)
                        .header("Authorization", "Bearer " + tokenDueno))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.leida").value(true));

        // ASSERT: contador baja a 0
        mockMvc.perform(get("/api/cliente/notificaciones")
                        .header("Authorization", "Bearer " + tokenDueno))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.noLeidas").value(0));

        // ACT 4: nuevo cambio real (EN_PRODUCCION -> TERMINADO) y marcar todas como leídas
        tallerPedidoService.avanzarEstado(
                pedido.getId(),
                new CambiarEstadoTallerRequest(EstadoPedidoV3.TERMINADO, null),
                operador.getEmail()
        );

        mockMvc.perform(patch("/api/cliente/notificaciones/leer-todas")
                        .header("Authorization", "Bearer " + tokenDueno))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.actualizadas").value(1))
                .andExpect(jsonPath("$.noLeidas").value(0));
    }

    @Test
    @DisplayName("UI Cabecera: renderiza campana de notificaciones, contador, panel desplegable y carga el módulo JS")
    void shouldRenderNotificationBellAndPanelInPublicHeader_whenHomeRequested() throws Exception {
        // ARRANGE
        var request = get("/");

        // ACT
        ResultActions result = mockMvc.perform(request);

        // ASSERT
        result.andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("id=\"notifWrap\""),
                        containsString("id=\"notifBtn\""),
                        containsString("id=\"notifCount\""),
                        containsString("id=\"notifPanel\""),
                        containsString("id=\"notifList\""),
                        containsString("id=\"notifMarkAllBtn\""),
                        containsString("/js/modulos/notificaciones-cliente.js")
                )));
    }

    @Test
    @DisplayName("Frontend JS: módulo notificaciones-cliente filtra rol CLIENTE, formatea badge y renderiza avisos con botón leer")
    void shouldFormatBadgeAndRenderClientNotificationListSafely_whenJsModuleExecuted() throws Exception {
        // ARRANGE
        assertTrue(Files.exists(NOTIF_JS_PATH), "Debe existir notificaciones-cliente.js");
        String script = """
                const assert = require('assert');
                const mod = require(process.argv[2]);

                assert.strictEqual(mod.esClienteAutenticado({ rol: 'CLIENTE', email: 'c@mz.com' }, 'jwt'), true);
                assert.strictEqual(mod.esClienteAutenticado({ rol: 'ADMIN', email: 'a@mz.com' }, 'jwt'), false);
                assert.strictEqual(mod.esClienteAutenticado({ rol: 'EMPLEADO', email: 'e@mz.com' }, 'jwt'), false);
                assert.strictEqual(mod.esClienteAutenticado(null, null), false);

                assert.strictEqual(mod.formatearContadorBadge(0), '');
                assert.strictEqual(mod.formatearContadorBadge(4), '4');
                assert.strictEqual(mod.formatearContadorBadge(140), '99+');

                const html = mod.renderListaNotificacionesHtml([
                  {
                    id: 12,
                    pedidoId: 44,
                    numeroPedido: '#MZ-2026-0044',
                    estadoNuevo: 'EN_PRODUCCION',
                    estadoNuevoEtiqueta: 'En producción',
                    mensaje: 'Tu pedido #MZ-2026-0044 pasó a En producción.',
                    leida: false,
                    fechaCreacion: new Date().toISOString()
                  }
                ]);
                assert(html.includes('#MZ-2026-0044'), 'Debe mostrar el número de pedido');
                assert(html.includes('En producción'), 'Debe mostrar el nuevo estado');
                assert(html.includes('data-notif-read="12"'), 'Debe incluir botón para marcar como leída');
                assert(html.includes('notif-item--unread'), 'Debe destacar avisos no leídos');
                """;

        // ACT
        NodeRunResult run = ejecutarScriptNode(script, NOTIF_JS_PATH.toString());

        // ASSERT
        assertEquals(0, run.exitCode(), "Fallo en módulo JS de notificaciones: " + run.output());
    }

    private Usuario persistirUsuario(String email, Rol rol) {
        Usuario u = new Usuario();
        u.setEmail(email);
        u.setNombre("Test " + rol.name());
        u.setPassword("encoded-test-password");
        u.setRol(rol);
        u.setActivo(true);
        return usuarioRepository.save(u);
    }

    private NodeRunResult ejecutarScriptNode(String scriptContent, String... args) throws IOException, InterruptedException {
        Path tempScript = Files.createTempFile("mz-notif-client-", ".cjs");
        try {
            Files.writeString(tempScript, scriptContent);
            List<String> command = new ArrayList<>();
            command.add("node");
            command.add(tempScript.toString());
            command.addAll(List.of(args));
            ProcessBuilder pb = new ProcessBuilder(command);
            pb.redirectErrorStream(true);
            Process process = pb.start();
            String output = new String(process.getInputStream().readAllBytes());
            int exitCode = process.waitFor();
            return new NodeRunResult(exitCode, output);
        } finally {
            Files.deleteIfExists(tempScript);
        }
    }

    private record NodeRunResult(int exitCode, String output) {
    }
}
