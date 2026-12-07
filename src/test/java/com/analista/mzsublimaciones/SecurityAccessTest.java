package com.analista.mzsublimaciones;

import com.analista.mzsublimaciones.Model.CategoriaProducto;
import com.analista.mzsublimaciones.Model.Cliente;
import com.analista.mzsublimaciones.Model.EstadoPedidoV3;
import com.analista.mzsublimaciones.Model.Pedido;
import com.analista.mzsublimaciones.Model.Rol;
import com.analista.mzsublimaciones.Model.TarifaEstampado;
import com.analista.mzsublimaciones.Model.TecnicaEstampado;
import com.analista.mzsublimaciones.Model.Usuario;
import com.analista.mzsublimaciones.Repository.ClienteRepository;
import com.analista.mzsublimaciones.Repository.PedidoRepository;
import com.analista.mzsublimaciones.Repository.TarifaEstampadoRepository;
import com.analista.mzsublimaciones.Repository.UsuarioRepository;
import com.analista.mzsublimaciones.Security.JwtAuthFilter;
import com.analista.mzsublimaciones.Service.JwtService;
import com.analista.mzsublimaciones.Storage.ObjectStorageService;
import com.analista.mzsublimaciones.Storage.ObjectUploadResult;
import com.analista.mzsublimaciones.Storage.StorageVisibility;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

import java.io.ByteArrayInputStream;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration security test suite for 3-role RBAC and dual JWT (Bearer + HttpOnly Cookie) authentication
 * following ATDD and AAA pattern. Covers CA-02 and CA-04 of [M01].
 */
@SpringBootTest
@AutoConfigureMockMvc
class SecurityAccessTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private ObjectStorageService objectStorageService;

    @Autowired
    private ClienteRepository clienteRepository;

    @Autowired
    private TarifaEstampadoRepository tarifaRepository;

    @Autowired
    private PedidoRepository pedidoRepository;

    @ParameterizedTest(name = "CA-02: Usuario anónimo recibe 401 en {0}")
    @ValueSource(strings = {
            "/api/pedidos",
            "/api/pagos",
            "/api/clientes",
            "/api/insumos",
            "/api/reportes/financiero",
            "/api/cliente/datos"
    })
    @DisplayName("CA-02: Rechaza con 401 Unauthorized a usuarios no autenticados en APIs protegidas")
    void shouldReturnUnauthorized_whenUnauthenticatedUserRequestsProtectedEndpoint(String endpoint) throws Exception {
        // ARRANGE
        var request = get(endpoint);

        // ACT
        ResultActions result = mockMvc.perform(request);

        // ASSERT
        result.andExpect(status().isUnauthorized());
    }

    @ParameterizedTest(name = "CA-02: Rol EMPLEADO recibe HTTP {1} en {0}")
    @CsvSource({
            "/api/pedidos, 200",
            "/api/pagos, 200",
            "/api/clientes, 200",
            "/api/insumos, 403",
            "/api/reportes/financiero, 403"
    })
    @WithMockUser(roles = "EMPLEADO")
    @DisplayName("CA-02: Aplica matriz de autorización para el rol EMPLEADO (taller, mostrador y caja sin reportes)")
    void shouldEnforceEmpleadoAccessMatrix_whenEndpointIsRequested(String endpoint, int expectedStatus) throws Exception {
        // ARRANGE
        var request = get(endpoint);

        // ACT
        ResultActions result = mockMvc.perform(request);

        // ASSERT
        result.andExpect(status().is(expectedStatus));
    }

    @ParameterizedTest(name = "CA-02: Rol CLIENTE recibe HTTP {1} en {0}")
    @CsvSource({
            "/api/pedidos, 403",
            "/api/pagos, 403",
            "/api/clientes, 403",
            "/api/insumos, 403",
            "/api/reportes/financiero, 403"
    })
    @WithMockUser(roles = "CLIENTE")
    @DisplayName("CA-02: Bloquea con 403 Forbidden al rol CLIENTE en APIs administrativas")
    void shouldEnforceClienteAccessMatrix_whenEndpointIsRequested(String endpoint, int expectedStatus) throws Exception {
        // ARRANGE
        var request = get(endpoint);

        // ACT
        ResultActions result = mockMvc.perform(request);

        // ASSERT
        result.andExpect(status().is(expectedStatus));
    }

    @ParameterizedTest(name = "CA-02: Rol ADMIN accede con 200 OK a {0}")
    @ValueSource(strings = {
            "/api/pedidos",
            "/api/pagos",
            "/api/clientes",
            "/api/insumos",
            "/api/reportes/financiero"
    })
    @WithMockUser(roles = "ADMIN")
    @DisplayName("CA-02: Permite acceso total (200 OK) al rol ADMIN en todas las APIs")
    void shouldAllowAccess_whenAdminRequestsAdminEndpoint(String endpoint) throws Exception {
        // ARRANGE
        var request = get(endpoint);

        // ACT
        ResultActions result = mockMvc.perform(request);

        // ASSERT
        result.andExpect(status().isOk());
    }

    @Test
    @DisplayName("CA-04: Autentica peticiones mediante cookie HttpOnly MZ_AUTH_TOKEN sin header Authorization")
    void shouldAuthenticateRequest_whenValidJwtCookieIsProvidedWithoutHeader() throws Exception {
        // ARRANGE
        String email = "cookie-client-test@mzsublimaciones.com";
        Usuario clienteUsuario = usuarioRepository.findByEmail(email)
                .orElseGet(() -> {
                    Usuario u = new Usuario("Cliente Cookie", email, passwordEncoder.encode("Secret123"), Rol.CLIENTE);
                    u.setActivo(true);
                    return usuarioRepository.save(u);
                });
        String token = jwtService.generarToken(clienteUsuario);
        var request = get("/api/cliente/datos")
                .cookie(new Cookie(JwtAuthFilter.AUTH_COOKIE_NAME, token));

        // ACT
        ResultActions result = mockMvc.perform(request);

        // ASSERT
        result.andExpect(status().isOk());
    }

    @ParameterizedTest(name = "CA-04: Token JWT inválido enviado vía {0} responde 401 Unauthorized")
    @ValueSource(strings = {"header", "cookie"})
    @DisplayName("CA-04: Rechaza tokens inválidos en header o cookie sin provocar error 500")
    void shouldReturnUnauthorized_whenInvalidJwtIsProvidedInHeaderOrCookie(String medium) throws Exception {
        // ARRANGE
        String invalidToken = "token.invalido.firma";
        var request = "header".equals(medium)
                ? get("/api/pedidos").header("Authorization", "Bearer " + invalidToken)
                : get("/api/pedidos").cookie(new Cookie(JwtAuthFilter.AUTH_COOKIE_NAME, invalidToken));

        // ACT
        ResultActions result = mockMvc.perform(request);

        // ASSERT
        result.andExpect(status().isUnauthorized());
    }

    @ParameterizedTest(name = "M02-RNF01: Anónimo recibe 401 en {0}")
    @ValueSource(strings = {
            "/api/insumos-base",
            "/api/insumos-base/consumibles",
            "/api/insumos-base/alertas",
            "/api/admin/tarifas",
            "/api/admin/productos"
    })
    @DisplayName("M02-RNF01: Rechaza con 401 Unauthorized a anónimos en endpoints administrativos de M02")
    void shouldReturnUnauthorized_whenUnauthenticatedUserRequestsM02Endpoints(String endpoint) throws Exception {
        // ARRANGE
        var request = get(endpoint);

        // ACT
        ResultActions result = mockMvc.perform(request);

        // ASSERT
        result.andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("M02-CA01/CA05: Consulta pública de tarifas expone tarifas activas sin costoInsumoTotal")
    void shouldAllowPublicAccessToOfficialSeedRatesWithoutCost_whenUnauthenticated() throws Exception {
        // ARRANGE
        List<TarifaEstampado> activas = tarifaRepository.findByActivoTrueOrderByTecnicaAscIdAsc().stream()
                .filter(t -> t.getCategoriaProducto() != CategoriaProducto.TAZA
                        || t.getTecnica() == TecnicaEstampado.SUBLIMACION)
                .toList();
        assertFalse(activas.isEmpty(), "Debe existir al menos una tarifa pública activa");
        var request = get("/api/publico/tarifas");

        // ACT
        ResultActions result = mockMvc.perform(request);

        // ASSERT
        result.andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(activas.size()))
                .andExpect(content().string(containsString(activas.get(0).getNombreEstampa())))
                .andExpect(content().string(containsString("\"precioTramo1\"")))
                .andExpect(content().string(not(containsString("costoInsumoTotal"))));
    }

    @ParameterizedTest(name = "M02-RNF01: Rol EMPLEADO recibe HTTP {1} en {0}")
    @CsvSource({
            "/api/insumos-base/consumibles, 200",
            "/api/insumos-base, 403",
            "/api/insumos-base/alertas, 403",
            "/api/admin/tarifas, 403",
            "/api/admin/productos, 403"
    })
    @WithMockUser(roles = "EMPLEADO")
    @DisplayName("M02-RNF01: Permite consumibles a EMPLEADO y bloquea inventario global, alertas y tarifas")
    void shouldEnforceM02EmpleadoAccessMatrix_whenEndpointIsRequested(String endpoint, int expectedStatus) throws Exception {
        // ARRANGE
        var request = get(endpoint);

        // ACT
        ResultActions result = mockMvc.perform(request);

        // ASSERT
        result.andExpect(status().is(expectedStatus));
    }

    @Test
    @WithMockUser(roles = "EMPLEADO")
    @DisplayName("M02-RN06: El listado de consumibles para EMPLEADO nunca expone costoUnitario")
    void shouldHideInternalCostField_whenEmpleadoListsConsumibles() throws Exception {
        // ARRANGE
        var request = get("/api/insumos-base/consumibles");

        // ACT
        ResultActions result = mockMvc.perform(request);

        // ASSERT
        result.andExpect(status().isOk())
                .andExpect(content().string(not(containsString("costoUnitario"))));
    }

    @ParameterizedTest(name = "M02-RNF01: Rol CLIENTE recibe HTTP {1} en {0}")
    @CsvSource({
            "/api/insumos-base/consumibles, 403",
            "/api/insumos-base, 403",
            "/api/admin/tarifas, 403",
            "/api/admin/productos, 403"
    })
    @WithMockUser(roles = "CLIENTE")
    @DisplayName("M02-RNF01: Bloquea con 403 Forbidden al rol CLIENTE en endpoints internos de M02")
    void shouldEnforceM02ClienteAccessMatrix_whenEndpointIsRequested(String endpoint, int expectedStatus) throws Exception {
        // ARRANGE
        var request = get(endpoint);

        // ACT
        ResultActions result = mockMvc.perform(request);

        // ASSERT
        result.andExpect(status().is(expectedStatus));
    }

    @ParameterizedTest(name = "M02-RNF01: Rol ADMIN accede con 200 OK a {0}")
    @ValueSource(strings = {
            "/api/insumos-base",
            "/api/insumos-base/consumibles",
            "/api/insumos-base/alertas",
            "/api/admin/tarifas",
            "/api/admin/productos"
    })
    @WithMockUser(roles = "ADMIN")
    @DisplayName("M02-RNF01: Permite acceso total al rol ADMIN en endpoints de insumos, alertas, tarifas y productos")
    void shouldAllowAdminAccessToM02Endpoints_whenAdminRequests(String endpoint) throws Exception {
        // ARRANGE
        var request = get(endpoint);

        // ACT
        ResultActions result = mockMvc.perform(request);

        // ASSERT
        result.andExpect(status().isOk());
    }

    @Test
    @DisplayName("M03-CA07 / RN-06: GET /api/publico/insumos-disponibles responde 200 OK sin costos ni stock numérico")
    void shouldAllowAnonymousPublicInsumosDisponiblesWithoutInternalFields_whenUnauthenticated() throws Exception {
        // ARRANGE
        var request = get("/api/publico/insumos-disponibles");

        // ACT
        ResultActions result = mockMvc.perform(request);

        // ASSERT
        result.andExpect(status().isOk())
                .andExpect(content().string(not(containsString("costoUnitario"))))
                .andExpect(content().string(not(containsString("stockActual"))))
                .andExpect(content().string(not(containsString("stockMinimo"))));
    }

    @Test
    @DisplayName("M03-CA03: POST /api/publico/carrito/cotizar es público (devuelve 400 por vacío, no 401/403)")
    void shouldAllowAnonymousPublicCartQuoteEndpoint_whenUnauthenticated() throws Exception {
        // ARRANGE
        var request = post("/api/publico/carrito/cotizar")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}");

        // ACT
        ResultActions result = mockMvc.perform(request);

        // ASSERT
        result.andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("M03-CA06: Anónimo recibe 401 Unauthorized al solicitar diseño privado de taller")
    void shouldReturnUnauthorized_whenAnonymousRequestsPrivateWorkshopDesign() throws Exception {
        // ARRANGE
        var request = get("/api/pedidos/disenos/privado")
                .param("storageKey", "private/disenos-clientes/test.png");

        // ACT
        ResultActions result = mockMvc.perform(request);

        // ASSERT
        result.andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(roles = "CLIENTE")
    @DisplayName("M03-CA06: Rol CLIENTE recibe 403 Forbidden al solicitar diseño privado de taller")
    void shouldReturnForbidden_whenClienteRequestsPrivateWorkshopDesign() throws Exception {
        // ARRANGE
        var request = get("/api/pedidos/disenos/privado")
                .param("storageKey", "private/disenos-clientes/test.png");

        // ACT
        ResultActions result = mockMvc.perform(request);

        // ASSERT
        result.andExpect(status().isForbidden());
    }

    @ParameterizedTest(name = "M03-CA06: Rol {0} recibe 400 Bad Request al pedir pack digital desde endpoint de taller")
    @ValueSource(strings = {"EMPLEADO", "ADMIN"})
    @DisplayName("M03-CA06: Rechaza con 400 Bad Request claves de packs digitales desde /api/pedidos/disenos/privado")
    void shouldRejectPackDigitalKeyWithBadRequest_whenEmpleadoOrAdminRequestsWorkshopDesign(String role)
            throws Exception {
        // ARRANGE
        var request = get("/api/pedidos/disenos/privado")
                .param("storageKey", "private/packs-digitales/pack.rar")
                .with(user("staff-test").roles(role));

        // ACT
        ResultActions result = mockMvc.perform(request);

        // ASSERT
        result.andExpect(status().isBadRequest());
    }

    @ParameterizedTest(name = "M04-RNF01: Anónimo recibe 401 en {0}")
    @ValueSource(strings = {
            "/api/admin/packs-digitales",
            "/api/cliente/descargas",
            "/cliente/packs/descargar/999999"
    })
    @DisplayName("M04-RNF01: Rechaza con 401 Unauthorized a anónimos en endpoints de Packs Digitales")
    void shouldReturnUnauthorized_whenAnonymousRequestsM04Endpoints(String endpoint) throws Exception {
        // ARRANGE
        var request = get(endpoint);

        // ACT
        ResultActions result = mockMvc.perform(request);

        // ASSERT
        result.andExpect(status().isUnauthorized());
    }

    @ParameterizedTest(name = "M04-RNF01: Rol EMPLEADO recibe 403 en {0}")
    @ValueSource(strings = {
            "/api/admin/packs-digitales",
            "/api/cliente/descargas",
            "/cliente/packs/descargar/999999"
    })
    @WithMockUser(roles = "EMPLEADO")
    @DisplayName("M04-RNF01: Bloquea con 403 Forbidden al rol EMPLEADO en CRUD y descargas de Packs Digitales")
    void shouldReturnForbidden_whenEmpleadoRequestsM04Endpoints(String endpoint) throws Exception {
        // ARRANGE
        var request = get(endpoint);

        // ACT
        ResultActions result = mockMvc.perform(request);

        // ASSERT
        result.andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "CLIENTE")
    @DisplayName("M04-CA02: Rol CLIENTE recibe 403 Forbidden en CRUD administrativo /api/admin/packs-digitales")
    void shouldReturnForbidden_whenClienteRequestsAdminPacksEndpoint() throws Exception {
        // ARRANGE
        var request = get("/api/admin/packs-digitales");

        // ACT
        ResultActions result = mockMvc.perform(request);

        // ASSERT
        result.andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("M04-CA04/CA06: Autentica Mis Descargas y descarga directa vía Cookie HttpOnly MZ_AUTH_TOKEN")
    void shouldAuthenticateDownloadAndMyDownloadsViaHttpOnlyCookie_whenClienteUsesCookie() throws Exception {
        // ARRANGE
        String email = "cookie-client-test@mzsublimaciones.com";
        Usuario clienteUsuario = usuarioRepository.findByEmail(email)
                .orElseGet(() -> {
                    Usuario u = new Usuario("Cliente Cookie", email, passwordEncoder.encode("Secret123"), Rol.CLIENTE);
                    u.setActivo(true);
                    return usuarioRepository.save(u);
                });
        String token = jwtService.generarToken(clienteUsuario);
        Cookie cookie = new Cookie(JwtAuthFilter.AUTH_COOKIE_NAME, token);

        // ACT
        ResultActions downloadsResult = mockMvc.perform(get("/api/cliente/descargas").cookie(cookie));
        ResultActions detailResult = mockMvc.perform(get("/cliente/packs/descargar/999999").cookie(cookie));

        // ASSERT
        downloadsResult.andExpect(status().isOk())
                .andExpect(content().string(not(containsString("archivoDigitalKey"))))
                .andExpect(content().string(not(containsString("costoFijo"))));
        detailResult.andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    @DisplayName("M04-CA02: Rol ADMIN accede con 200 OK a /api/admin/packs-digitales")
    void shouldAllowAdminAccessToAdminPacksEndpoint_whenAdminRequests() throws Exception {
        // ARRANGE
        var request = get("/api/admin/packs-digitales");

        // ACT
        ResultActions result = mockMvc.perform(request);

        // ASSERT
        result.andExpect(status().isOk());
    }

    @ParameterizedTest(name = "M05-RNF01: Anónimo recibe 401 en POST {0}")
    @ValueSource(strings = {
            "/api/publico/checkout/mercadopago",
            "/api/cliente/pedidos/999999/saldo-preferencia"
    })
    @DisplayName("M05-RNF01: Rechaza con 401 Unauthorized a anónimos en endpoints de Checkout Pro y Saldo")
    void shouldReturnUnauthorized_whenAnonymousRequestsM05CheckoutEndpoints(String endpoint) throws Exception {
        // ARRANGE
        var request = post(endpoint)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}");

        // ACT
        ResultActions result = mockMvc.perform(request);

        // ASSERT
        result.andExpect(status().isUnauthorized());
    }

    @ParameterizedTest(name = "M05-RNF01: Rol EMPLEADO recibe 403 en POST {0}")
    @ValueSource(strings = {
            "/api/publico/checkout/mercadopago",
            "/api/cliente/pedidos/999999/saldo-preferencia"
    })
    @WithMockUser(roles = "EMPLEADO")
    @DisplayName("M05-RNF01: Bloquea con 403 Forbidden al rol EMPLEADO en Checkout Pro web y preferencia de saldo cliente")
    void shouldReturnForbidden_whenEmpleadoRequestsM05CheckoutEndpoints(String endpoint) throws Exception {
        // ARRANGE
        var request = post(endpoint)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}");

        // ACT
        ResultActions result = mockMvc.perform(request);

        // ASSERT
        result.andExpect(status().isForbidden());
    }

    @ParameterizedTest(name = "M05-CA02: Rol {0} accede al endpoint Checkout Pro (devuelve 400 por payload vacío)")
    @ValueSource(strings = {"CLIENTE", "ADMIN"})
    @DisplayName("M05-CA02: Permite a CLIENTE y ADMIN alcanzar POST /api/publico/checkout/mercadopago")
    void shouldAllowClienteAndAdminToReachCheckoutEndpoint_whenAuthenticated(String role) throws Exception {
        // ARRANGE
        var request = post("/api/publico/checkout/mercadopago")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}")
                .with(user("cliente-m05@mzsublimaciones.com").roles(role));

        // ACT
        ResultActions result = mockMvc.perform(request);

        // ASSERT
        result.andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("M05-CA03: Autentica generación de preferencia de saldo vía Cookie HttpOnly MZ_AUTH_TOKEN")
    void shouldAuthenticateSaldoPreferenciaViaHttpOnlyCookie_whenClienteUsesCookie() throws Exception {
        // ARRANGE
        String email = "cookie-client-test@mzsublimaciones.com";
        Usuario clienteUsuario = usuarioRepository.findByEmail(email)
                .orElseGet(() -> {
                    Usuario u = new Usuario("Cliente Cookie", email, passwordEncoder.encode("Secret123"), Rol.CLIENTE);
                    u.setActivo(true);
                    return usuarioRepository.save(u);
                });
        String token = jwtService.generarToken(clienteUsuario);
        Cookie cookie = new Cookie(JwtAuthFilter.AUTH_COOKIE_NAME, token);

        // ACT
        ResultActions result = mockMvc.perform(
                post("/api/cliente/pedidos/999999/saldo-preferencia").cookie(cookie)
        );

        // ASSERT
        result.andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("M06-RNF01: Anónimo recibe 401 Unauthorized en Mostrador y Caja M06")
    void shouldReturnUnauthorized_whenAnonymousRequestsM06Endpoints() throws Exception {
        // ARRANGE
        var reqPresencial = post("/api/pedidos/presencial").contentType(MediaType.APPLICATION_JSON).content("{}");
        var reqSaldo = post("/api/pagos/caja/saldo").contentType(MediaType.APPLICATION_JSON).content("{}");
        var reqResumen = get("/api/pagos/caja/pedido/999999");

        // ACT & ASSERT
        mockMvc.perform(reqPresencial).andExpect(status().isUnauthorized());
        mockMvc.perform(reqSaldo).andExpect(status().isUnauthorized());
        mockMvc.perform(reqResumen).andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(roles = "CLIENTE")
    @DisplayName("M06-RNF01: Rol CLIENTE recibe 403 Forbidden en Mostrador y Caja M06")
    void shouldReturnForbidden_whenClienteRequestsM06Endpoints() throws Exception {
        // ARRANGE
        var reqPresencial = post("/api/pedidos/presencial").contentType(MediaType.APPLICATION_JSON).content("{}");
        var reqSaldo = post("/api/pagos/caja/saldo").contentType(MediaType.APPLICATION_JSON).content("{}");
        var reqResumen = get("/api/pagos/caja/pedido/999999");

        // ACT & ASSERT
        mockMvc.perform(reqPresencial).andExpect(status().isForbidden());
        mockMvc.perform(reqSaldo).andExpect(status().isForbidden());
        mockMvc.perform(reqResumen).andExpect(status().isForbidden());
    }

    @ParameterizedTest(name = "M06-CA01/CA05: Rol {0} accede a POST mostrador y caja (400 por payload vacío)")
    @ValueSource(strings = {"EMPLEADO", "ADMIN"})
    @DisplayName("M06-CA01/CA05: Permite a EMPLEADO y ADMIN alcanzar POST /api/pedidos/presencial y /api/pagos/caja/saldo")
    void shouldAllowEmpleadoAndAdminToReachM06PostEndpoints_whenAuthenticated(String role) throws Exception {
        // ARRANGE
        var reqPresencial = post("/api/pedidos/presencial")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}")
                .with(user("operador-m06@mzsublimaciones.com").roles(role));
        var reqSaldo = post("/api/pagos/caja/saldo")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}")
                .with(user("operador-m06@mzsublimaciones.com").roles(role));

        // ACT
        ResultActions resPresencial = mockMvc.perform(reqPresencial);
        ResultActions resSaldo = mockMvc.perform(reqSaldo);

        // ASSERT
        resPresencial.andExpect(status().isBadRequest());
        resSaldo.andExpect(status().isBadRequest());
    }

    @ParameterizedTest(name = "M06-CA07: Rol {0} accede a GET /api/pagos/caja/pedido/999999 (404 si no existe)")
    @ValueSource(strings = {"EMPLEADO", "ADMIN"})
    @DisplayName("M06-CA07: Permite a EMPLEADO y ADMIN consultar resumen de caja")
    void shouldAllowEmpleadoAndAdminToQueryCajaSummary_whenAuthenticated(String role) throws Exception {
        // ARRANGE
        var reqResumen = get("/api/pagos/caja/pedido/999999")
                .with(user("operador-m06@mzsublimaciones.com").roles(role));

        // ACT
        ResultActions result = mockMvc.perform(reqResumen);

        // ASSERT
        result.andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("M07-RNF01: Anónimo recibe 401 Unauthorized en endpoints de Taller")
    void shouldReturnUnauthorized_whenAnonymousRequestsM07TallerEndpoints() throws Exception {
        // ARRANGE
        var reqQueue = get("/api/pedidos/taller");
        var reqDetail = get("/api/pedidos/taller/999999");
        var reqEstado = post("/api/pedidos/taller/999999/estado").contentType(MediaType.APPLICATION_JSON).content("{}");
        var reqCancelar = post("/api/pedidos/taller/999999/cancelar").contentType(MediaType.APPLICATION_JSON).content("{}");

        // ACT & ASSERT
        mockMvc.perform(reqQueue).andExpect(status().isUnauthorized());
        mockMvc.perform(reqDetail).andExpect(status().isUnauthorized());
        mockMvc.perform(reqEstado).andExpect(status().isUnauthorized());
        mockMvc.perform(reqCancelar).andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(roles = "CLIENTE")
    @DisplayName("M07-RNF01: Rol CLIENTE recibe 403 Forbidden en endpoints de Taller")
    void shouldReturnForbidden_whenClienteRequestsM07TallerEndpoints() throws Exception {
        // ARRANGE
        var reqQueue = get("/api/pedidos/taller");
        var reqDetail = get("/api/pedidos/taller/999999");
        var reqEstado = post("/api/pedidos/taller/999999/estado").contentType(MediaType.APPLICATION_JSON).content("{}");
        var reqCancelar = post("/api/pedidos/taller/999999/cancelar").contentType(MediaType.APPLICATION_JSON).content("{}");

        // ACT & ASSERT
        mockMvc.perform(reqQueue).andExpect(status().isForbidden());
        mockMvc.perform(reqDetail).andExpect(status().isForbidden());
        mockMvc.perform(reqEstado).andExpect(status().isForbidden());
        mockMvc.perform(reqCancelar).andExpect(status().isForbidden());
    }

    @ParameterizedTest(name = "M07-CA06: Rol {0} accede a endpoints de Taller (cola 200, detalle/cancelar 404, estado vacío 400)")
    @ValueSource(strings = {"EMPLEADO", "ADMIN"})
    @DisplayName("M07-CA06: Permite a EMPLEADO y ADMIN acceder a cola, detalle, avance de estado y cancelación")
    void shouldAllowEmpleadoAndAdminToAccessM07TallerEndpoints_whenAuthenticated(String role) throws Exception {
        // ARRANGE
        var reqQueue = get("/api/pedidos/taller").with(user("taller-m07@mzsublimaciones.com").roles(role));
        var reqDetail = get("/api/pedidos/taller/999999").with(user("taller-m07@mzsublimaciones.com").roles(role));
        var reqEstado = post("/api/pedidos/taller/999999/estado")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}")
                .with(user("taller-m07@mzsublimaciones.com").roles(role));
        var reqCancelar = post("/api/pedidos/taller/999999/cancelar")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}")
                .with(user("taller-m07@mzsublimaciones.com").roles(role));

        // ACT & ASSERT
        mockMvc.perform(reqQueue).andExpect(status().isOk());
        mockMvc.perform(reqDetail).andExpect(status().isNotFound());
        mockMvc.perform(reqEstado).andExpect(status().isBadRequest());
        mockMvc.perform(reqCancelar).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("M08-RNF01: Anónimo recibe 401 Unauthorized en reportes M08 y bandeja admin de notificaciones")
    void shouldReturnUnauthorized_whenAnonymousRequestsM08Endpoints() throws Exception {
        // ARRANGE
        var reqDashboard = get("/api/reportes/dashboard");
        var reqGanancias = get("/api/reportes/ganancias");
        var reqAlertas = get("/api/reportes/alertas");
        var reqNotifs = get("/api/admin/notificaciones-email");
        var reqRetry = post("/api/admin/notificaciones-email/999999/reintentar");

        // ACT & ASSERT
        mockMvc.perform(reqDashboard).andExpect(status().isUnauthorized());
        mockMvc.perform(reqGanancias).andExpect(status().isUnauthorized());
        mockMvc.perform(reqAlertas).andExpect(status().isUnauthorized());
        mockMvc.perform(reqNotifs).andExpect(status().isUnauthorized());
        mockMvc.perform(reqRetry).andExpect(status().isUnauthorized());
    }

    @ParameterizedTest(name = "M08-RNF01: Rol {0} recibe 403 Forbidden en reportes M08 y bandeja admin de notificaciones")
    @ValueSource(strings = {"EMPLEADO", "CLIENTE"})
    @DisplayName("M08-RNF01: Bloquea a EMPLEADO y CLIENTE en /api/reportes/** y /api/admin/notificaciones-email/**")
    void shouldReturnForbidden_whenNonAdminRequestsM08Endpoints(String role) throws Exception {
        // ARRANGE
        var reqDashboard = get("/api/reportes/dashboard").with(user("no-admin-m08@mzsublimaciones.com").roles(role));
        var reqGanancias = get("/api/reportes/ganancias").with(user("no-admin-m08@mzsublimaciones.com").roles(role));
        var reqAlertas = get("/api/reportes/alertas").with(user("no-admin-m08@mzsublimaciones.com").roles(role));
        var reqNotifs = get("/api/admin/notificaciones-email").with(user("no-admin-m08@mzsublimaciones.com").roles(role));
        var reqRetry = post("/api/admin/notificaciones-email/999999/reintentar")
                .with(user("no-admin-m08@mzsublimaciones.com").roles(role));

        // ACT & ASSERT
        mockMvc.perform(reqDashboard).andExpect(status().isForbidden());
        mockMvc.perform(reqGanancias).andExpect(status().isForbidden());
        mockMvc.perform(reqAlertas).andExpect(status().isForbidden());
        mockMvc.perform(reqNotifs).andExpect(status().isForbidden());
        mockMvc.perform(reqRetry).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "admin-m08@mzsublimaciones.com", roles = "ADMIN")
    @DisplayName("M08-CA06: ADMIN accede a dashboard, ganancias, alertas y bandeja de notificaciones email")
    void shouldAllowAdminToAccessM08Endpoints_whenAuthenticatedAsAdmin() throws Exception {
        // ARRANGE
        var reqDashboard = get("/api/reportes/dashboard");
        var reqGanancias = get("/api/reportes/ganancias");
        var reqAlertas = get("/api/reportes/alertas");
        var reqNotifs = get("/api/admin/notificaciones-email");
        var reqRetry = post("/api/admin/notificaciones-email/999999/reintentar");

        // ACT & ASSERT
        mockMvc.perform(reqDashboard).andExpect(status().isOk());
        mockMvc.perform(reqGanancias).andExpect(status().isOk());
        mockMvc.perform(reqAlertas).andExpect(status().isOk());
        mockMvc.perform(reqNotifs).andExpect(status().isOk());
        mockMvc.perform(reqRetry).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Mobile Fase 0.5: GET /api/auth/me exige autenticación (401 anónimo, 200 con Bearer JWT)")
    void shouldProtectAuthMeWithBearerJwt_whenRequestedAnonymouslyAndAuthenticated() throws Exception {
        // ARRANGE
        String email = "mobile-me-test@mzsublimaciones.com";
        Usuario clienteUsuario = usuarioRepository.findByEmail(email)
                .orElseGet(() -> {
                    Usuario u = new Usuario("Cliente Mobile", email, passwordEncoder.encode("Secret123"), Rol.CLIENTE);
                    u.setActivo(true);
                    return usuarioRepository.save(u);
                });
        String token = jwtService.generarToken(clienteUsuario);

        // ACT
        ResultActions anonResult = mockMvc.perform(get("/api/auth/me"));
        ResultActions authResult = mockMvc.perform(
                get("/api/auth/me").header("Authorization", "Bearer " + token)
        );

        // ASSERT
        anonResult.andExpect(status().isUnauthorized());
        authResult.andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.rol").value("CLIENTE"))
                .andExpect(content().string(not(containsString("password"))));
    }

    @Test
    @DisplayName("Mobile Fase 0.5: GET /api/publico/taller y puente /app/pago-retorno son accesibles sin sesión")
    void shouldExposePublicTallerAndMobileReturnBridge_whenUnauthenticated() throws Exception {
        // ARRANGE
        var tallerReq = get("/api/publico/taller");
        var validBridgeReq = get("/app/pago-retorno")
                .param("pago", "aprobado")
                .param("pedidoId", "15")
                .param("redirect", "mzsublimaciones://pago-retorno");
        var maliciousBridgeReq = get("/app/pago-retorno")
                .param("pago", "aprobado")
                .param("pedidoId", "15")
                .param("redirect", "https://evil.example/phish");

        // ACT & ASSERT
        mockMvc.perform(tallerReq)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.address").isNotEmpty());
        mockMvc.perform(validBridgeReq)
                .andExpect(status().isFound());
        mockMvc.perform(maliciousBridgeReq)
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Pedidos BugFix: GET /api/pedidos/disenos/privado completa el despacho ASYNC con JWT real sin Access Denied")
    void shouldStreamPrivateWorkshopDesignAsAttachment_whenAdminAuthenticatesWithJwtAndAsyncDispatches()
            throws Exception {
        // ARRANGE
        String email = "admin-async-test@mz.com";
        Usuario admin = usuarioRepository.findByEmail(email)
                .orElseGet(() -> {
                    Usuario u = new Usuario("Admin Async", email, passwordEncoder.encode("Secret123"), Rol.ADMIN);
                    u.setActivo(true);
                    return usuarioRepository.save(u);
                });
        String token = jwtService.generarToken(admin);
        byte[] png = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A};
        ObjectUploadResult uploaded = objectStorageService.upload(
                StorageVisibility.PRIVATE,
                "disenos-clientes",
                "logo-prueba.png",
                "image/png",
                new ByteArrayInputStream(png),
                png.length
        );

        try {
            // ACT
            MvcResult asyncResult = mockMvc.perform(get("/api/pedidos/disenos/privado")
                            .param("storageKey", uploaded.key())
                            .param("download", "true")
                            .param("filename", "logo-prueba.png")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(request().asyncStarted())
                    .andReturn();
            ResultActions finalResult = mockMvc.perform(asyncDispatch(asyncResult));

            // ASSERT
            finalResult.andExpect(status().isOk())
                    .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("attachment")))
                    .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("logo-prueba.png")))
                    .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                    .andExpect(content().contentType(MediaType.IMAGE_PNG))
                    .andExpect(content().bytes(png));
        } finally {
            objectStorageService.deleteIfExists(uploaded.key());
        }
    }

    @Test
    @DisplayName("Estado Admin E2E: ADMIN cambia estado vía PUT /api/pedidos/{id}/estado y CLIENTE lo ve en /api/cliente/pedidos")
    void shouldAllowAdminToChangeOrderStatusAndReflectUpdatedStatusInClientePerfil_whenUsingRealJwt()
            throws Exception {
        // ARRANGE
        Usuario admin = usuarioRepository.findByEmail("admin-estado-e2e@mz.com")
                .orElseGet(() -> {
                    Usuario u = new Usuario("Admin Estado", "admin-estado-e2e@mz.com",
                            passwordEncoder.encode("Secret123"), Rol.ADMIN);
                    u.setActivo(true);
                    return usuarioRepository.save(u);
                });
        Usuario clienteUser = usuarioRepository.findByEmail("cliente-estado-e2e@mz.com")
                .orElseGet(() -> {
                    Usuario u = new Usuario("Cliente Estado", "cliente-estado-e2e@mz.com",
                            passwordEncoder.encode("Secret123"), Rol.CLIENTE);
                    u.setActivo(true);
                    return usuarioRepository.save(u);
                });
        Cliente cliente = clienteRepository.findByUsuarioId(clienteUser.getId())
                .orElseGet(() -> {
                    Cliente c = new Cliente();
                    c.setUsuario(clienteUser);
                    c.setNombre("Cliente Estado");
                    c.setEmail(clienteUser.getEmail());
                    return clienteRepository.save(c);
                });

        Pedido pedido = new Pedido();
        pedido.setCliente(cliente);
        pedido.setDetalle("Remera Test E2E");
        pedido.setCantidad(1);
        pedido.setMonto(12000.0);
        pedido.setSaldoRestante(0.0);
        pedido.setPagado(true);
        pedido.setEstado("confirmado");
        pedido.setEstadoV3(EstadoPedidoV3.CONFIRMADO);
        Pedido saved = pedidoRepository.save(pedido);

        String adminToken = jwtService.generarToken(admin);
        String clienteToken = jwtService.generarToken(clienteUser);

        try {
            // ACT & ASSERT
            mockMvc.perform(put("/api/pedidos/" + saved.getId() + "/estado")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"estado\":\"en_produccion\"}"))
                    .andExpect(status().isUnauthorized());

            mockMvc.perform(put("/api/pedidos/" + saved.getId() + "/estado")
                            .header("Authorization", "Bearer " + clienteToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"estado\":\"en_produccion\"}"))
                    .andExpect(status().isForbidden());

            mockMvc.perform(put("/api/pedidos/" + saved.getId() + "/estado")
                            .header("Authorization", "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"estado\":\"en_produccion\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.estado").value("produccion"))
                    .andExpect(jsonPath("$.estadoV3").value("EN_PRODUCCION"));

            mockMvc.perform(get("/api/cliente/pedidos")
                            .header("Authorization", "Bearer " + clienteToken))
                    .andExpect(status().isOk())
                    .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")))
                    .andExpect(jsonPath("$[?(@.id==" + saved.getId() + ")].estado").value("produccion"))
                    .andExpect(jsonPath("$[?(@.id==" + saved.getId() + ")].estadoV3").value("EN_PRODUCCION"));
        } finally {
            pedidoRepository.deleteById(saved.getId());
        }
    }

    @Test
    @DisplayName("Fecha Entrega E2E: ADMIN actualiza fechaEntrega vía PUT /api/pedidos/{id}/fecha-entrega y CLIENTE la ve en /api/cliente/pedidos")
    void shouldAllowAdminToSetFechaEntregaAndReflectInClientePerfil_whenUsingRealJwt() throws Exception {
        // ARRANGE
        Usuario admin = usuarioRepository.findByEmail("admin-estado-e2e@mz.com")
                .orElseGet(() -> {
                    Usuario u = new Usuario("Admin Estado", "admin-estado-e2e@mz.com",
                            passwordEncoder.encode("Secret123"), Rol.ADMIN);
                    u.setActivo(true);
                    return usuarioRepository.save(u);
                });
        Usuario clienteUser = usuarioRepository.findByEmail("cliente-estado-e2e@mz.com")
                .orElseGet(() -> {
                    Usuario u = new Usuario("Cliente Estado", "cliente-estado-e2e@mz.com",
                            passwordEncoder.encode("Secret123"), Rol.CLIENTE);
                    u.setActivo(true);
                    return usuarioRepository.save(u);
                });
        Cliente cliente = clienteRepository.findByUsuarioId(clienteUser.getId())
                .orElseGet(() -> {
                    Cliente c = new Cliente();
                    c.setUsuario(clienteUser);
                    c.setNombre("Cliente Estado");
                    c.setEmail(clienteUser.getEmail());
                    return clienteRepository.save(c);
                });

        Pedido pedido = new Pedido();
        pedido.setCliente(cliente);
        pedido.setDetalle("Remera Fecha E2E");
        pedido.setCantidad(1);
        pedido.setMonto(12000.0);
        pedido.setSaldoRestante(0.0);
        pedido.setPagado(true);
        pedido.setEstado("confirmado");
        pedido.setEstadoV3(EstadoPedidoV3.CONFIRMADO);
        Pedido saved = pedidoRepository.save(pedido);

        String adminToken = jwtService.generarToken(admin);
        String clienteToken = jwtService.generarToken(clienteUser);

        try {
            // ACT & ASSERT
            mockMvc.perform(put("/api/pedidos/" + saved.getId() + "/fecha-entrega")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"fechaEntrega\":\"2026-12-25\"}"))
                    .andExpect(status().isUnauthorized());

            mockMvc.perform(put("/api/pedidos/" + saved.getId() + "/fecha-entrega")
                            .header("Authorization", "Bearer " + clienteToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"fechaEntrega\":\"2026-12-25\"}"))
                    .andExpect(status().isForbidden());

            mockMvc.perform(put("/api/pedidos/" + saved.getId() + "/fecha-entrega")
                            .header("Authorization", "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"fechaEntrega\":\"2026-12-25\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.fechaEntrega").value("2026-12-25"));

            mockMvc.perform(get("/api/cliente/pedidos")
                            .header("Authorization", "Bearer " + clienteToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[?(@.id==" + saved.getId() + ")].fechaEntrega").value("2026-12-25"));
        } finally {
            pedidoRepository.deleteById(saved.getId());
        }
    }
}
