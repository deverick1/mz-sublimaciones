package com.analista.mzsublimaciones;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import com.analista.mzsublimaciones.Service.ConfiguracionPagoService;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Suite TDD AAA para Configuración ADMIN de datos bancarios / transferencia y exposición en checkout.
 */
@SpringBootTest
@AutoConfigureMockMvc
class ConfiguracionPagoTest {

    private static final Path CONFIG_PAGO_JS_PATH = Path.of("src/main/resources/static/js/config-pago.js").toAbsolutePath();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ConfiguracionPagoService configuracionPagoService;

    @Test
    @DisplayName("GET /api/publico/configuracion-pago expone datos bancarios vigentes sin requerir autenticación")
    void shouldReturnPaymentConfigPublicly_whenUnauthenticatedGetRequested() throws Exception {
        // ARRANGE
        var request = get("/api/publico/configuracion-pago");

        // ACT
        ResultActions result = mockMvc.perform(request);

        // ASSERT
        result.andExpect(status().isOk())
                .andExpect(jsonPath("$.titular").isNotEmpty())
                .andExpect(jsonPath("$.alias").isNotEmpty())
                .andExpect(jsonPath("$.cbu").isNotEmpty())
                .andExpect(jsonPath("$.banco").isNotEmpty())
                .andExpect(jsonPath("$.whatsappComprobante").isNotEmpty());
    }

    @Test
    @Transactional
    @DisplayName("Solo ADMIN actualiza datos de transferencia (EMPLEADO/CLIENTE reciben 403, CBU inválido 400) y se refleja en endpoint público")
    void shouldAllowOnlyAdminToUpdatePaymentConfigAndReflectPublicly_whenPutCalled() throws Exception {
        // ARRANGE
        String invalidBody = """
                {
                  "titular": "MZ Sublimaciones",
                  "alias": "NUEVO.ALIAS.MZ",
                  "cbu": "",
                  "banco": "Banco Nación",
                  "whatsappComprobante": "+54 9 3624-112233",
                  "instruccionesExtra": "Enviar comprobante."
                }
                """;
        String validBody = """
                {
                  "titular": "Taller MZ S.R.L.",
                  "alias": "MZ.TALLER.MP",
                  "cbu": "0000003100099988877766",
                  "banco": "Mercado Pago",
                  "whatsappComprobante": "+54 9 3624-112233",
                  "instruccionesExtra": "Indicá tu número de pedido al transferir."
                }
                """;

        // ACT
        ResultActions empleadoRes = mockMvc.perform(put("/api/admin/configuracion-pago")
                .with(user("empleado@mz.test").roles("EMPLEADO"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(validBody));

        ResultActions clienteRes = mockMvc.perform(put("/api/admin/configuracion-pago")
                .with(user("cliente@mz.test").roles("CLIENTE"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(validBody));

        ResultActions badCbuRes = mockMvc.perform(put("/api/admin/configuracion-pago")
                .with(user("admin@mz.test").roles("ADMIN"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(invalidBody));

        ResultActions adminRes = mockMvc.perform(put("/api/admin/configuracion-pago")
                .with(user("admin@mz.test").roles("ADMIN"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(validBody));

        // ASSERT
        empleadoRes.andExpect(status().isForbidden());
        clienteRes.andExpect(status().isForbidden());
        badCbuRes.andExpect(status().isBadRequest());

        adminRes.andExpect(status().isOk())
                .andExpect(jsonPath("$.alias").value("MZ.TALLER.MP"))
                .andExpect(jsonPath("$.cbu").value("0000003100099988877766"))
                .andExpect(jsonPath("$.titular").value("Taller MZ S.R.L."))
                .andExpect(jsonPath("$.banco").value("Mercado Pago"))
                .andExpect(jsonPath("$.whatsappComprobante").value("5493624112233"));

        mockMvc.perform(get("/api/publico/configuracion-pago"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.alias").value("MZ.TALLER.MP"))
                .andExpect(jsonPath("$.cbu").value("0000003100099988877766"))
                .andExpect(jsonPath("$.titular").value("Taller MZ S.R.L."))
                .andExpect(jsonPath("$.whatsappComprobante").value("5493624112233"));

        String instrucciones = configuracionPagoService.construirInstruccionesTransferencia(99);
        assertTrue(instrucciones.contains("MZ.TALLER.MP"));
        assertTrue(instrucciones.contains("0000003100099988877766"));
        assertTrue(instrucciones.contains("#99"));
    }

    @Test
    @DisplayName("/admin renderiza tarjeta #configPagoCard para ADMIN y /carrito expone nodos dinámicos bancarios")
    void shouldRenderPaymentConfigFormInAdminAndDynamicBankIdsInCarrito_whenViewsRequested() throws Exception {
        // ARRANGE
        var adminReq = get("/admin");
        var carritoReq = get("/carrito");

        // ACT
        ResultActions adminRes = mockMvc.perform(adminReq);
        ResultActions carritoRes = mockMvc.perform(carritoReq);

        // ASSERT
        adminRes.andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("id=\"configPagoCard\""),
                        containsString("id=\"configPagoForm\""),
                        containsString("id=\"cfgPagoTitular\""),
                        containsString("id=\"cfgPagoAlias\""),
                        containsString("id=\"cfgPagoCbu\""),
                        containsString("id=\"cfgPagoBanco\""),
                        containsString("id=\"cfgPagoWhatsapp\""),
                        containsString("id=\"cfgPagoInstrucciones\""),
                        containsString("js/config-pago.js")
                )));

        carritoRes.andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("id=\"bankAliasValue\""),
                        containsString("id=\"bankCbuValue\""),
                        containsString("id=\"bankTitularValue\""),
                        containsString("id=\"bankBancoValue\""),
                        containsString("id=\"bankInstructionsValue\"")
                )));
    }

    @Test
    @DisplayName("config-pago.js normaliza WhatsApp y valida reglas bancarias en frontend")
    void shouldValidateAndNormalizePaymentConfigInFrontendHelper_whenNodeEvaluated() throws Exception {
        // ARRANGE
        assertTrue(Files.exists(CONFIG_PAGO_JS_PATH), "Debe existir static/js/config-pago.js");
        String script = """
                const assert = require('assert');
                const ConfigPago = require(process.argv[2]);
                assert.strictEqual(ConfigPago.normalizarWhatsapp('+54 9 3624-112233'), '5493624112233');

                const ok = ConfigPago.validarConfiguracionPago({
                    titular: 'MZ Sublimaciones',
                    alias: 'MZ.ALIAS',
                    cbu: '0000003100010002000300',
                    banco: 'Banco del Chaco',
                    whatsappComprobante: '+54 9 3624-112233'
                });
                assert.strictEqual(ok.valido, true);

                const badAlias = ConfigPago.validarConfiguracionPago({
                    titular: 'MZ Sublimaciones',
                    alias: '   ',
                    cbu: '0000003100010002000300',
                    banco: 'Banco del Chaco',
                    whatsappComprobante: '5493624112233'
                });
                assert.strictEqual(badAlias.valido, false);
                assert.strictEqual(badAlias.campo, 'alias');

                const badCbu = ConfigPago.validarConfiguracionPago({
                    titular: 'MZ Sublimaciones',
                    alias: 'MZ.ALIAS',
                    cbu: '1234',
                    banco: 'Banco del Chaco',
                    whatsappComprobante: '5493624112233'
                });
                assert.strictEqual(badCbu.valido, false);
                assert.strictEqual(badCbu.campo, 'cbu');

                const badWa = ConfigPago.validarConfiguracionPago({
                    titular: 'MZ Sublimaciones',
                    alias: 'MZ.ALIAS',
                    cbu: '0000003100010002000300',
                    banco: 'Banco del Chaco',
                    whatsappComprobante: '123'
                });
                assert.strictEqual(badWa.valido, false);
                assert.strictEqual(badWa.campo, 'whatsappComprobante');
                """;

        // ACT
        NodeRunResult run = ejecutarScriptNode(script, CONFIG_PAGO_JS_PATH.toString());

        // ASSERT
        assertEquals(0, run.exitCode(), "Fallo en validaciones de config-pago.js: " + run.output());
    }

    private NodeRunResult ejecutarScriptNode(String scriptContent, String moduleArg) throws IOException, InterruptedException {
        Path tempScript = Files.createTempFile("mz-cfg-pago-node-", ".cjs");
        try {
            Files.writeString(tempScript, scriptContent);
            ProcessBuilder pb = new ProcessBuilder(List.of("node", tempScript.toString(), moduleArg));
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
