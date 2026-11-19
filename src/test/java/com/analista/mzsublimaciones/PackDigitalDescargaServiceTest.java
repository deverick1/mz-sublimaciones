package com.analista.mzsublimaciones;

import com.analista.mzsublimaciones.Dto.ClienteDescargaDto;
import com.analista.mzsublimaciones.Model.Cliente;
import com.analista.mzsublimaciones.Model.Pedido;
import com.analista.mzsublimaciones.Model.PedidoItem;
import com.analista.mzsublimaciones.Model.Producto;
import com.analista.mzsublimaciones.Model.Rol;
import com.analista.mzsublimaciones.Model.TipoProducto;
import com.analista.mzsublimaciones.Model.Usuario;
import com.analista.mzsublimaciones.Repository.ClienteRepository;
import com.analista.mzsublimaciones.Repository.PedidoItemRepository;
import com.analista.mzsublimaciones.Repository.ProductoRepository;
import com.analista.mzsublimaciones.Repository.UsuarioRepository;
import com.analista.mzsublimaciones.Service.PackDigitalDescargaService;
import com.analista.mzsublimaciones.Storage.ObjectStorageService;
import com.analista.mzsublimaciones.Storage.StoredObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit test suite for {@link PackDigitalDescargaService} following ATDD and AAA pattern.
 * Covers Acceptance Criteria CA-04, CA-05, CA-06 and Business Rules RN-02, RN-03, RN-04 of [M04].
 */
class PackDigitalDescargaServiceTest {

    private PedidoItemRepository pedidoItemRepository;
    private ProductoRepository productoRepository;
    private UsuarioRepository usuarioRepository;
    private ClienteRepository clienteRepository;
    private ObjectStorageService objectStorageService;
    private PackDigitalDescargaService descargaService;

    @BeforeEach
    void setUp() {
        pedidoItemRepository = mock(PedidoItemRepository.class);
        productoRepository = mock(ProductoRepository.class);
        usuarioRepository = mock(UsuarioRepository.class);
        clienteRepository = mock(ClienteRepository.class);
        objectStorageService = mock(ObjectStorageService.class);
        descargaService = new PackDigitalDescargaService(
                pedidoItemRepository,
                productoRepository,
                usuarioRepository,
                clienteRepository,
                objectStorageService
        );
    }

    @Test
    @DisplayName("CA-04 / RN-01: Prepara descarga streaming y audita contador cuando es propietario y saldo es 0.00")
    void shouldPrepareStreamingDownloadAndAuditCount_whenOwnerAndPaidInFull() throws Exception {
        // ARRANGE
        Usuario ana = crearUsuario(100L, "ana@correo.com", Rol.CLIENTE);
        Cliente clienteAna = crearCliente(10, ana);
        Producto pack = crearPackDigital(30, "Pack Escolar", "private/packs-digitales/escolar.rar", true);
        Pedido pedido = crearPedido(500, clienteAna, 8500.0, 0.0, true, "pagado_disponible");
        PedidoItem item = crearItem(55, pedido, pack.getId(), true, 2);

        StoredObject storedObject = new StoredObject(
                "private/packs-digitales/escolar.rar",
                "application/vnd.rar",
                1024L,
                new ByteArrayInputStream(new byte[]{0x52, 0x61, 0x72})
        );

        when(usuarioRepository.findByEmail("ana@correo.com")).thenReturn(Optional.of(ana));
        when(pedidoItemRepository.findById(55)).thenReturn(Optional.of(item));
        when(productoRepository.findById(30)).thenReturn(Optional.of(pack));
        when(objectStorageService.openStream("private/packs-digitales/escolar.rar")).thenReturn(storedObject);

        // ACT
        PackDigitalDescargaService.DescargaPackPreparada resultado =
                descargaService.prepararDescargaSegura(55, "ana@correo.com");

        // ASSERT
        assertSame(storedObject, resultado.storedObject());
        assertEquals("escolar.rar", resultado.nombreArchivo());
        assertEquals("application/vnd.rar", resultado.contentType());
        assertEquals(3, item.getDescargasRealizadas());
        assertNotNull(item.getUltimaDescargaEn());
        verify(pedidoItemRepository).save(item);
        verify(objectStorageService).openStream("private/packs-digitales/escolar.rar");
    }

    @Test
    @DisplayName("CA-05 / RN-04: Comprador pagado conserva su descarga aunque el pack haya sido desactivado")
    void shouldAllowDownloadForPaidOwner_whenPackWasSoftDeletedLater() throws Exception {
        // ARRANGE
        Usuario ana = crearUsuario(100L, "ana@correo.com", Rol.CLIENTE);
        Cliente clienteAna = crearCliente(10, ana);
        Producto packDesactivado = crearPackDigital(30, "Pack Viejo", "private/packs-digitales/viejo.zip", false);
        packDesactivado.setPublicado(false);
        Pedido pedido = crearPedido(501, clienteAna, 6000.0, 0.0, true, "pagado_disponible");
        PedidoItem item = crearItem(56, pedido, 30, true, 0);

        StoredObject storedObject = new StoredObject(
                "private/packs-digitales/viejo.zip",
                "application/zip",
                500L,
                new ByteArrayInputStream(new byte[]{0x50, 0x4B})
        );

        when(usuarioRepository.findByEmail("ana@correo.com")).thenReturn(Optional.of(ana));
        when(pedidoItemRepository.findById(56)).thenReturn(Optional.of(item));
        when(productoRepository.findById(30)).thenReturn(Optional.of(packDesactivado));
        when(objectStorageService.openStream("private/packs-digitales/viejo.zip")).thenReturn(storedObject);

        // ACT
        PackDigitalDescargaService.DescargaPackPreparada resultado =
                descargaService.prepararDescargaSegura(56, "ana@correo.com");

        // ASSERT
        assertSame(storedObject, resultado.storedObject());
        assertEquals(1, item.getDescargasRealizadas());
    }

    @Test
    @DisplayName("CA-04 / RN-02: Rechaza con 403 Forbidden (Anti-IDOR) cuando un usuario intenta descargar pack ajeno")
    void shouldThrowForbiddenAntiIdor_whenRequesterIsNotOrderOwner() throws Exception {
        // ARRANGE
        Usuario ana = crearUsuario(100L, "ana@correo.com", Rol.CLIENTE);
        Usuario intruso = crearUsuario(200L, "intruso@correo.com", Rol.CLIENTE);
        Cliente clienteAna = crearCliente(10, ana);
        Producto pack = crearPackDigital(30, "Pack Escolar", "private/packs-digitales/escolar.rar", true);
        Pedido pedido = crearPedido(500, clienteAna, 8500.0, 0.0, true, "pagado_disponible");
        PedidoItem item = crearItem(55, pedido, 30, true, 0);

        when(usuarioRepository.findByEmail("intruso@correo.com")).thenReturn(Optional.of(intruso));
        when(pedidoItemRepository.findById(55)).thenReturn(Optional.of(item));
        when(productoRepository.findById(30)).thenReturn(Optional.of(pack));

        // ACT & ASSERT
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> descargaService.prepararDescargaSegura(55, "intruso@correo.com")
        );

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
        assertEquals("No tenés permiso para descargar este pack digital", exception.getReason());
        verify(objectStorageService, never()).openStream(anyString());
    }

    @ParameterizedTest(name = "CA-04 / RN-03: Bloquea con 409 Conflict condición \"{0}\"")
    @CsvSource({
            "SENADO_50, 4250.0, false, false, senado",
            "DESCARGA_DESHABILITADA, 0.0, true, false, pagado_disponible",
            "CANCELADO, 0.0, true, true, cancelado"
    })
    @DisplayName("CA-04 / RN-03: Bloquea con 409 Conflict cuando saldo_pendiente > 0, descarga deshabilitada o cancelado")
    void shouldBlockDownloadWithConflict_whenBalancePendingOrDisabledOrCancelled(
            String condition,
            double saldoRestante,
            boolean pagado,
            boolean descargaHabilitada,
            String estado
    ) throws Exception {
        // ARRANGE
        Usuario ana = crearUsuario(100L, "ana@correo.com", Rol.CLIENTE);
        Cliente clienteAna = crearCliente(10, ana);
        Producto pack = crearPackDigital(30, "Pack Escolar", "private/packs-digitales/escolar.rar", true);
        Pedido pedido = crearPedido(502, clienteAna, 8500.0, saldoRestante, pagado, estado);
        PedidoItem item = crearItem(57, pedido, 30, descargaHabilitada, 0);

        when(usuarioRepository.findByEmail("ana@correo.com")).thenReturn(Optional.of(ana));
        when(pedidoItemRepository.findById(57)).thenReturn(Optional.of(item));
        when(productoRepository.findById(30)).thenReturn(Optional.of(pack));

        // ACT & ASSERT
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> descargaService.prepararDescargaSegura(57, "ana@correo.com")
        );

        assertNotNull(condition);
        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        assertEquals("La descarga se habilita únicamente al saldar el 100% del pedido", exception.getReason());
        verify(objectStorageService, never()).openStream(anyString());
    }

    @Test
    @DisplayName("CA-05: Bloquea durante Seña 50% y desbloquea al completar saldo restante 100%")
    void shouldUnlockDownloadAfterRemainingBalanceIsPaid_whenOrderTransitionsFromDepositToPaid() throws Exception {
        // ARRANGE
        Usuario ana = crearUsuario(100L, "ana@correo.com", Rol.CLIENTE);
        Cliente clienteAna = crearCliente(10, ana);
        Producto pack = crearPackDigital(30, "Pack Escolar", "private/packs-digitales/escolar.rar", true);
        Pedido pedido = crearPedido(503, clienteAna, 8500.0, 4250.0, false, "senado");
        PedidoItem item = crearItem(58, pedido, 30, false, 0);

        StoredObject storedObject = new StoredObject(
                "private/packs-digitales/escolar.rar",
                "application/vnd.rar",
                1024L,
                new ByteArrayInputStream(new byte[]{0x52, 0x61, 0x72})
        );

        when(usuarioRepository.findByEmail("ana@correo.com")).thenReturn(Optional.of(ana));
        when(pedidoItemRepository.findById(58)).thenReturn(Optional.of(item));
        when(productoRepository.findById(30)).thenReturn(Optional.of(pack));
        when(objectStorageService.openStream("private/packs-digitales/escolar.rar")).thenReturn(storedObject);

        // ACT & ASSERT — Primero señado 50% (bloqueado 409)
        ResponseStatusException blocked = assertThrows(
                ResponseStatusException.class,
                () -> descargaService.prepararDescargaSegura(58, "ana@correo.com")
        );
        assertEquals(HttpStatus.CONFLICT, blocked.getStatusCode());

        // ARRANGE — Luego salda el 50% restante
        pedido.setSaldoRestante(0.0);
        pedido.setPagado(true);
        pedido.setEstado("pagado_disponible");
        item.setDescargaHabilitada(true);

        // ACT
        PackDigitalDescargaService.DescargaPackPreparada unlocked =
                descargaService.prepararDescargaSegura(58, "ana@correo.com");

        // ASSERT
        assertSame(storedObject, unlocked.storedObject());
        verify(objectStorageService).openStream("private/packs-digitales/escolar.rar");
    }

    @Test
    @DisplayName("CA-04: Responde 404 si no existe el detalle y 400 si corresponde a un producto físico")
    void shouldRejectPhysicalItemOrMissingDetail_whenItemIsNotDownloadablePack() {
        // ARRANGE
        Usuario ana = crearUsuario(100L, "ana@correo.com", Rol.CLIENTE);
        Cliente clienteAna = crearCliente(10, ana);
        Producto fisico = new Producto();
        fisico.setId(40);
        fisico.setTipo(TipoProducto.FISICO_PERSONALIZADO);

        Pedido pedido = crearPedido(504, clienteAna, 15000.0, 0.0, true, "entregado");
        PedidoItem itemFisico = crearItem(59, pedido, 40, false, 0);

        when(usuarioRepository.findByEmail("ana@correo.com")).thenReturn(Optional.of(ana));
        when(pedidoItemRepository.findById(9999)).thenReturn(Optional.empty());
        when(pedidoItemRepository.findById(59)).thenReturn(Optional.of(itemFisico));
        when(productoRepository.findById(40)).thenReturn(Optional.of(fisico));

        // ACT & ASSERT
        ResponseStatusException notFound = assertThrows(
                ResponseStatusException.class,
                () -> descargaService.prepararDescargaSegura(9999, "ana@correo.com")
        );
        ResponseStatusException badRequest = assertThrows(
                ResponseStatusException.class,
                () -> descargaService.prepararDescargaSegura(59, "ana@correo.com")
        );

        assertEquals(HttpStatus.NOT_FOUND, notFound.getStatusCode());
        assertEquals("Detalle de compra no encontrado", notFound.getReason());
        assertEquals(HttpStatus.BAD_REQUEST, badRequest.getStatusCode());
        assertEquals("El ítem solicitado no corresponde a un pack digital", badRequest.getReason());
    }

    @Test
    @DisplayName("CA-06 / RN-06: Lista únicamente packs digitales propios diferenciando señados 50% vs saldados")
    void shouldListOnlyClientDigitalPacksDifferentiatingDepositVsPaid_whenFetchingMyDownloads() {
        // ARRANGE
        Usuario ana = crearUsuario(100L, "ana@correo.com", Rol.CLIENTE);
        Cliente clienteAna = crearCliente(10, ana);

        Producto packSenado = crearPackDigital(30, "Pack Señado", "private/packs-digitales/senado.rar", true);
        Producto packPagado = crearPackDigital(31, "Pack Pagado", "private/packs-digitales/pagado.zip", true);
        Producto fisico = new Producto();
        fisico.setId(40);
        fisico.setTipo(TipoProducto.FISICO_LISO);

        Pedido pedidoSenado = crearPedido(601, clienteAna, 8500.0, 4250.0, false, "senado");
        Pedido pedidoPagado = crearPedido(602, clienteAna, 7000.0, 0.0, true, "pagado_disponible");
        Pedido pedidoCancelado = crearPedido(603, clienteAna, 5000.0, 5000.0, false, "cancelado");

        PedidoItem itemSenado = crearItem(71, pedidoSenado, 30, false, 0);
        PedidoItem itemPagado = crearItem(72, pedidoPagado, 31, true, 1);
        PedidoItem itemFisico = crearItem(73, pedidoPagado, 40, false, 0);
        PedidoItem itemCancelado = crearItem(74, pedidoCancelado, 30, false, 0);

        when(usuarioRepository.findByEmail("ana@correo.com")).thenReturn(Optional.of(ana));
        when(clienteRepository.findByUsuarioId(100L)).thenReturn(Optional.of(clienteAna));
        when(pedidoItemRepository.findByPedidoClienteIdOrderByIdDesc(10))
                .thenReturn(List.of(itemSenado, itemPagado, itemFisico, itemCancelado));
        when(productoRepository.findAllById(any())).thenReturn(List.of(packSenado, packPagado, fisico));

        // ACT
        List<ClienteDescargaDto> descargas = descargaService.listarDescargasCliente("ana@correo.com");

        // ASSERT
        assertEquals(2, descargas.size());

        ClienteDescargaDto dtoSenado = descargas.get(0);
        assertEquals(71, dtoSenado.detalleId());
        assertEquals(new BigDecimal("4250.00"), dtoSenado.saldoPendiente());
        assertFalse(dtoSenado.descargaHabilitada());
        assertNull(dtoSenado.descargaUrl());

        ClienteDescargaDto dtoPagado = descargas.get(1);
        assertEquals(72, dtoPagado.detalleId());
        assertEquals(new BigDecimal("0.00"), dtoPagado.saldoPendiente());
        assertTrue(dtoPagado.descargaHabilitada());
        assertEquals("/cliente/packs/descargar/72", dtoPagado.descargaUrl());
        assertEquals(1, dtoPagado.descargasRealizadas());
    }

    private Usuario crearUsuario(Long id, String email, Rol rol) {
        Usuario u = new Usuario("Test", email, "hash", rol);
        u.setId(id);
        u.setActivo(true);
        return u;
    }

    private Cliente crearCliente(int id, Usuario usuario) {
        Cliente c = new Cliente();
        c.setId(id);
        c.setUsuario(usuario);
        c.setEmail(usuario.getEmail());
        return c;
    }

    private Producto crearPackDigital(int id, String nombre, String key, boolean activo) {
        Producto p = new Producto();
        p.setId(id);
        p.setNombre(nombre);
        p.setTipo(TipoProducto.DIGITAL_PACK);
        p.setArchivoDigitalKey(key);
        p.setArchivoDigitalNombre(key.substring(key.lastIndexOf('/') + 1));
        p.setArchivoDigitalContentType(key.endsWith(".zip") ? "application/zip" : "application/vnd.rar");
        p.setArchivoDigitalTamanoBytes(1024L);
        p.setActivo(activo);
        p.setPublicado(activo);
        return p;
    }

    private Pedido crearPedido(int id, Cliente cliente, double monto, double saldo, boolean pagado, String estado) {
        Pedido p = new Pedido();
        p.setId(id);
        p.setCliente(cliente);
        p.setMonto(monto);
        p.setSaldoRestante(saldo);
        p.setPagado(pagado);
        p.setEstado(estado);
        return p;
    }

    private PedidoItem crearItem(int id, Pedido pedido, int productoId, boolean descargaHabilitada, int realizadas) {
        PedidoItem item = new PedidoItem();
        item.setId(id);
        item.setPedido(pedido);
        item.setProductoId(productoId);
        item.setNombreProducto("Pack");
        item.setCantidad(1);
        item.setDescargaHabilitada(descargaHabilitada);
        item.setDescargasRealizadas(realizadas);
        return item;
    }
}
