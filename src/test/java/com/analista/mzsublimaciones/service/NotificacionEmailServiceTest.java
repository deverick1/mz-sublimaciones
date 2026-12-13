package com.analista.mzsublimaciones.service;

import com.analista.mzsublimaciones.dto.request.CambiarEstadoTallerRequest;
import com.analista.mzsublimaciones.dto.response.MpPagoDetalle;
import com.analista.mzsublimaciones.dto.response.NotificacionEmailDto;
import com.analista.mzsublimaciones.dto.response.PedidoNotificacionEvent;
import com.analista.mzsublimaciones.model.Cliente;
import com.analista.mzsublimaciones.model.EstadoNotificacionEmail;
import com.analista.mzsublimaciones.model.EstadoPedidoV3;
import com.analista.mzsublimaciones.model.NotificacionEmail;
import com.analista.mzsublimaciones.model.Pedido;
import com.analista.mzsublimaciones.model.PedidoItem;
import com.analista.mzsublimaciones.model.Producto;
import com.analista.mzsublimaciones.model.Rol;
import com.analista.mzsublimaciones.model.TipoNotificacionEmail;
import com.analista.mzsublimaciones.model.TipoPago;
import com.analista.mzsublimaciones.model.TipoProducto;
import com.analista.mzsublimaciones.model.Usuario;
import com.analista.mzsublimaciones.repository.DetallePedidoArchivoRepository;
import com.analista.mzsublimaciones.repository.InsumoBaseRepository;
import com.analista.mzsublimaciones.repository.MovimientoStockRepository;
import com.analista.mzsublimaciones.repository.NotificacionEmailRepository;
import com.analista.mzsublimaciones.repository.PagoRepository;
import com.analista.mzsublimaciones.repository.PedidoRepository;
import com.analista.mzsublimaciones.repository.ProductoRepository;
import com.analista.mzsublimaciones.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Unit test suite for {@link NotificacionEmailService} and domain event triggers following ATDD and AAA pattern.
 * Covers Acceptance Criteria CA-01, CA-02 and Business Rules RN-01, RN-06 of [M08].
 */
@ExtendWith(MockitoExtension.class)
class NotificacionEmailServiceTest {

    @Mock
    private NotificacionEmailRepository notificacionEmailRepository;

    @Mock
    private PedidoRepository pedidoRepository;

    @Mock
    private JavaMailSender mailSender;

    private NotificacionEmailService notificacionService;

    @BeforeEach
    void setUp() {
        notificacionService = new NotificacionEmailService(
                notificacionEmailRepository,
                pedidoRepository,
                mailSender,
                true,
                "no-reply@mzsublimaciones.com"
        );
    }

    @ParameterizedTest(name = "CA-01: Envía notificación {0} con SMTP activo y marca ENVIADO")
    @EnumSource(TipoNotificacionEmail.class)
    @DisplayName("CA-01: Envía email y persiste NotificacionEmail en ENVIADO cuando SMTP responde OK")
    void shouldSendAndPersistSentNotification_whenMailEnabledAndPedidoHasEmail(TipoNotificacionEmail tipo) {
        // ARRANGE
        Pedido pedido = crearPedido(700, "MZ-WEB-700", "cliente@mz.com", null);
        when(pedidoRepository.findById(700)).thenReturn(Optional.of(pedido));
        when(notificacionEmailRepository.save(any(NotificacionEmail.class)))
                .thenAnswer(inv -> {
                    NotificacionEmail entity = inv.getArgument(0);
                    if (entity.getId() == null) {
                        entity.setId(1L);
                    }
                    return entity;
                });

        // ACT
        notificacionService.enviarNotificacionAsync(700, tipo);

        // ASSERT
        ArgumentCaptor<SimpleMailMessage> mailCaptor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(mailCaptor.capture());
        SimpleMailMessage enviado = mailCaptor.getValue();
        assertEquals("no-reply@mzsublimaciones.com", enviado.getFrom());
        assertNotNull(enviado.getTo());
        assertEquals("cliente@mz.com", enviado.getTo()[0]);
        assertTrue(enviado.getSubject() != null && enviado.getSubject().contains("MZ-WEB-700"));

        ArgumentCaptor<NotificacionEmail> entityCaptor = ArgumentCaptor.forClass(NotificacionEmail.class);
        verify(notificacionEmailRepository, org.mockito.Mockito.atLeastOnce()).save(entityCaptor.capture());
        NotificacionEmail finalGuardado = entityCaptor.getValue();
        assertEquals(tipo, finalGuardado.getTipo());
        assertEquals(EstadoNotificacionEmail.ENVIADO, finalGuardado.getEstado());
        assertEquals(1, finalGuardado.getIntentos());
        assertNull(finalGuardado.getUltimoError());
        assertNotNull(finalGuardado.getFechaEnvio());
    }

    @Test
    @DisplayName("CA-01/RN-01: Captura error SMTP sin relanzar excepción y guarda NotificacionEmail en ERROR")
    void shouldPersistErrorWithoutThrowing_whenSmtpFails() {
        // ARRANGE
        Pedido pedido = crearPedido(701, "MZ-WEB-701", null, "fallback@mz.com");
        when(pedidoRepository.findById(701)).thenReturn(Optional.of(pedido));
        when(notificacionEmailRepository.save(any(NotificacionEmail.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        doThrow(new MailSendException("SMTP timeout 587")).when(mailSender).send(any(SimpleMailMessage.class));

        // ACT
        assertDoesNotThrow(() -> notificacionService.enviarNotificacionAsync(701, TipoNotificacionEmail.PAGO_CONFIRMADO));

        // ASSERT
        ArgumentCaptor<NotificacionEmail> captor = ArgumentCaptor.forClass(NotificacionEmail.class);
        verify(notificacionEmailRepository, org.mockito.Mockito.atLeastOnce()).save(captor.capture());
        NotificacionEmail guardado = captor.getValue();
        assertEquals("fallback@mz.com", guardado.getDestinatario());
        assertEquals(EstadoNotificacionEmail.ERROR, guardado.getEstado());
        assertEquals(1, guardado.getIntentos());
        assertNotNull(guardado.getUltimoError());
        assertTrue(guardado.getUltimoError().contains("SMTP timeout 587"));
        assertNull(guardado.getFechaEnvio());
    }

    @Test
    @DisplayName("CA-01: Omite envío silenciosamente si el pedido no posee emailContacto ni Cliente.email válido")
    void shouldSkipNotification_whenPedidoHasNoValidEmail() {
        // ARRANGE
        Pedido pedido = crearPedido(702, "MZ-POS-702", null, "   ");
        when(pedidoRepository.findById(702)).thenReturn(Optional.of(pedido));

        // ACT
        assertDoesNotThrow(() -> notificacionService.enviarNotificacionAsync(702, TipoNotificacionEmail.PEDIDO_TERMINADO));

        // ASSERT
        verifyNoInteractions(mailSender);
        verifyNoInteractions(notificacionEmailRepository);
    }

    @Test
    @DisplayName("CA-01/CA-06: Persiste PENDIENTE sin invocar JavaMailSender cuando app.mail.enabled es false")
    void shouldPersistPendingWithoutSending_whenMailDisabled() {
        // ARRANGE
        NotificacionEmailService disabledService = new NotificacionEmailService(
                notificacionEmailRepository,
                pedidoRepository,
                mailSender,
                false,
                "no-reply@mzsublimaciones.com"
        );
        Pedido pedido = crearPedido(703, "MZ-WEB-703", "cliente@mz.com", null);
        when(pedidoRepository.findById(703)).thenReturn(Optional.of(pedido));
        when(notificacionEmailRepository.save(any(NotificacionEmail.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        // ACT
        disabledService.enviarNotificacionAsync(703, TipoNotificacionEmail.PAGO_CONFIRMADO);

        // ASSERT
        verifyNoInteractions(mailSender);
        ArgumentCaptor<NotificacionEmail> captor = ArgumentCaptor.forClass(NotificacionEmail.class);
        verify(notificacionEmailRepository).save(captor.capture());
        NotificacionEmail guardado = captor.getValue();
        assertEquals(EstadoNotificacionEmail.PENDIENTE, guardado.getEstado());
        assertEquals(0, guardado.getIntentos());
        assertNull(guardado.getFechaEnvio());
    }

    @Test
    @DisplayName("CA-02: Reintenta notificación en ERROR incrementando intentos y marcándola ENVIADO")
    void shouldRetryErrorNotificationAndMarkSent_whenStatusIsError() {
        // ARRANGE
        Pedido pedido = crearPedido(704, "MZ-WEB-704", "cliente@mz.com", null);
        NotificacionEmail notif = new NotificacionEmail();
        notif.setId(50L);
        notif.setPedido(pedido);
        notif.setDestinatario("cliente@mz.com");
        notif.setTipo(TipoNotificacionEmail.PAGO_CONFIRMADO);
        notif.setEstado(EstadoNotificacionEmail.ERROR);
        notif.setIntentos(1);
        notif.setUltimoError("Timeout previo");
        notif.setFechaCreacion(LocalDateTime.of(2026, 11, 20, 10, 0));

        when(notificacionEmailRepository.findById(50L)).thenReturn(Optional.of(notif));
        when(notificacionEmailRepository.save(any(NotificacionEmail.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        // ACT
        NotificacionEmailDto dto = notificacionService.reintentarNotificacion(50L);

        // ASSERT
        verify(mailSender).send(any(SimpleMailMessage.class));
        assertEquals(EstadoNotificacionEmail.ENVIADO, dto.estado());
        assertEquals(2, dto.intentos());
        assertNull(dto.ultimoError());
        assertNotNull(dto.fechaEnvio());
    }

    @Test
    @DisplayName("CA-02: Rechaza reintentar notificación ya ENVIADO con 409 CONFLICT")
    void shouldRejectRetryWithConflict_whenNotificationAlreadySent() {
        // ARRANGE
        Pedido pedido = crearPedido(705, "MZ-WEB-705", "cliente@mz.com", null);
        NotificacionEmail enviada = new NotificacionEmail();
        enviada.setId(51L);
        enviada.setPedido(pedido);
        enviada.setDestinatario("cliente@mz.com");
        enviada.setTipo(TipoNotificacionEmail.PEDIDO_TERMINADO);
        enviada.setEstado(EstadoNotificacionEmail.ENVIADO);
        enviada.setIntentos(1);
        enviada.setFechaCreacion(LocalDateTime.of(2026, 11, 20, 10, 0));
        enviada.setFechaEnvio(LocalDateTime.of(2026, 11, 20, 10, 1));

        when(notificacionEmailRepository.findById(51L)).thenReturn(Optional.of(enviada));

        // ACT
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> notificacionService.reintentarNotificacion(51L));

        // ASSERT
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals("La notificación ya fue enviada", ex.getReason());
        verifyNoInteractions(mailSender);
    }

    @Test
    @DisplayName("CA-02: Lanza 404 NOT_FOUND al reintentar notificación inexistente")
    void shouldThrowNotFound_whenRetryingNonExistentNotification() {
        // ARRANGE
        when(notificacionEmailRepository.findById(999L)).thenReturn(Optional.empty());

        // ACT
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> notificacionService.reintentarNotificacion(999L));

        // ASSERT
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        assertEquals("Notificación no encontrada", ex.getReason());
    }

    @Test
    @DisplayName("CA-02: Filtra bandeja admin de notificaciones por estado y/o pedidoId")
    void shouldFilterNotificationsByStatusAndPedidoId_whenListingInbox() {
        // ARRANGE
        Pedido pedido = crearPedido(706, "MZ-WEB-706", "cliente@mz.com", null);
        NotificacionEmail notif = new NotificacionEmail();
        notif.setId(60L);
        notif.setPedido(pedido);
        notif.setDestinatario("cliente@mz.com");
        notif.setTipo(TipoNotificacionEmail.PAGO_CONFIRMADO);
        notif.setEstado(EstadoNotificacionEmail.ERROR);
        notif.setIntentos(1);
        notif.setFechaCreacion(LocalDateTime.of(2026, 11, 20, 12, 0));

        when(notificacionEmailRepository.findByEstadoAndPedidoIdOrderByFechaCreacionDesc(EstadoNotificacionEmail.ERROR, 706))
                .thenReturn(List.of(notif));
        when(notificacionEmailRepository.findAllByOrderByFechaCreacionDesc())
                .thenReturn(List.of(notif));

        // ACT
        List<NotificacionEmailDto> filtradas = notificacionService.listarNotificaciones(EstadoNotificacionEmail.ERROR, 706);
        List<NotificacionEmailDto> todas = notificacionService.listarNotificaciones(null, null);

        // ASSERT
        assertEquals(1, filtradas.size());
        assertEquals(60L, filtradas.get(0).id());
        assertEquals(706, filtradas.get(0).pedidoId());
        assertEquals(1, todas.size());
    }

    @Test
    @DisplayName("CA-01: TallerPedidoService publica PEDIDO_TERMINADO al transicionar EN_PRODUCCION -> TERMINADO")
    void shouldPublishPedidoTerminadoEvent_whenTallerTransitionsOrderToTerminado() {
        // ARRANGE
        PedidoRepository repoPedido = mock(PedidoRepository.class);
        DetallePedidoArchivoRepository repoArchivo = mock(DetallePedidoArchivoRepository.class);
        InsumoBaseRepository repoInsumo = mock(InsumoBaseRepository.class);
        MovimientoStockRepository repoMov = mock(MovimientoStockRepository.class);
        UsuarioRepository repoUsuario = mock(UsuarioRepository.class);
        ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);

        TallerPedidoService tallerService = new TallerPedidoService(
                repoPedido, repoArchivo, repoInsumo, repoMov, repoUsuario, publisher
        );

        Usuario empleado = new Usuario();
        empleado.setId(7L);
        empleado.setEmail("taller@mz.com");
        empleado.setRol(Rol.EMPLEADO);
        empleado.setActivo(true);

        Pedido pedido = crearPedido(710, "MZ-TALLER-710", "cliente@mz.com", null);
        pedido.setEstadoV3(EstadoPedidoV3.EN_PRODUCCION);
        pedido.setTotalDecimal(new BigDecimal("15000.00"));
        pedido.setMontoPagado(new BigDecimal("7500.00"));
        pedido.setSaldoPendiente(new BigDecimal("7500.00"));
        pedido.setItems(List.of());

        when(repoUsuario.findByEmail("taller@mz.com")).thenReturn(Optional.of(empleado));
        when(repoPedido.findByIdForUpdate(710)).thenReturn(Optional.of(pedido));
        when(repoPedido.save(any(Pedido.class))).thenAnswer(inv -> inv.getArgument(0));

        // ACT
        tallerService.avanzarEstado(710, new CambiarEstadoTallerRequest(EstadoPedidoV3.TERMINADO, "Listo"), "taller@mz.com");

        // ASSERT
        ArgumentCaptor<Object> eventCaptor = ArgumentCaptor.forClass(Object.class);
        verify(publisher, atLeastOnce()).publishEvent(eventCaptor.capture());
        PedidoNotificacionEvent event = eventCaptor.getAllValues().stream()
                .filter(PedidoNotificacionEvent.class::isInstance)
                .map(PedidoNotificacionEvent.class::cast)
                .findFirst()
                .orElseThrow();
        assertEquals(710, event.pedidoId());
        assertEquals(TipoNotificacionEmail.PEDIDO_TERMINADO, event.tipo());
    }

    @Test
    @DisplayName("CA-01: MercadoPagoWebhookService publica PAGO_CONFIRMADO al acreditar un pago")
    void shouldPublishPagoConfirmadoEvent_whenWebhookCreditsPayment() {
        // ARRANGE
        PedidoRepository repoPedido = mock(PedidoRepository.class);
        PagoRepository repoPago = mock(PagoRepository.class);
        ProductoRepository repoProducto = mock(ProductoRepository.class);
        InsumoBaseRepository repoInsumo = mock(InsumoBaseRepository.class);
        MovimientoStockRepository repoMov = mock(MovimientoStockRepository.class);
        ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);

        MercadoPagoWebhookService webhookService = new MercadoPagoWebhookService(
                repoPedido, repoPago, repoProducto, repoInsumo, repoMov, publisher
        );

        Producto pack = new Producto();
        pack.setId(99);
        pack.setTipo(TipoProducto.DIGITAL_PACK);

        PedidoItem item = new PedidoItem();
        item.setProductoId(99);
        item.setCantidad(1);

        Pedido pedido = crearPedido(711, "MZ-WEB-711", "cliente@mz.com", null);
        pedido.setEstadoV3(EstadoPedidoV3.PENDIENTE_PAGO);
        pedido.setTotalDecimal(new BigDecimal("10000.00"));
        pedido.setMontoPagado(new BigDecimal("0.00"));
        pedido.setSaldoPendiente(new BigDecimal("10000.00"));
        pedido.setItems(List.of(item));

        when(repoPedido.findByIdForUpdate(711)).thenReturn(Optional.of(pedido));
        when(repoPago.existsByMpPaymentId("mp-pay-711")).thenReturn(false);
        when(repoProducto.findById(99)).thenReturn(Optional.of(pack));

        MpPagoDetalle pagoDetalle = new MpPagoDetalle(
                "mp-pay-711", "approved", "accredited", new BigDecimal("10000.00"),
                "711", 711, TipoPago.TOTAL_100
        );

        // ACT
        webhookService.procesarNotificacionPago(pagoDetalle);

        // ASSERT
        ArgumentCaptor<Object> eventCaptor = ArgumentCaptor.forClass(Object.class);
        verify(publisher, atLeastOnce()).publishEvent(eventCaptor.capture());
        PedidoNotificacionEvent event = eventCaptor.getAllValues().stream()
                .filter(PedidoNotificacionEvent.class::isInstance)
                .map(PedidoNotificacionEvent.class::cast)
                .findFirst()
                .orElseThrow();
        assertEquals(711, event.pedidoId());
        assertEquals(TipoNotificacionEmail.PAGO_CONFIRMADO, event.tipo());
    }

    private Pedido crearPedido(int id, String codigo, String emailContacto, String clienteEmail) {
        Cliente cliente = new Cliente();
        cliente.setId(500 + id);
        cliente.setNombre("Cliente");
        cliente.setApellido("Test");
        cliente.setEmail(clienteEmail);

        Pedido pedido = new Pedido();
        pedido.setId(id);
        pedido.setCodigo(codigo);
        pedido.setCliente(cliente);
        pedido.setEmailContacto(emailContacto);
        pedido.setTotalDecimal(new BigDecimal("20000.00"));
        pedido.setMontoPagado(new BigDecimal("10000.00"));
        pedido.setSaldoPendiente(new BigDecimal("10000.00"));
        return pedido;
    }
}
