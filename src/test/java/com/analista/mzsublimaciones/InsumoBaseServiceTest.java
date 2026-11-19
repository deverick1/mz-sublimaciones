package com.analista.mzsublimaciones;

import com.analista.mzsublimaciones.Dto.AlertasStockResponse;
import com.analista.mzsublimaciones.Dto.ConsumoInsumoRequest;
import com.analista.mzsublimaciones.Dto.InsumoBaseRequest;
import com.analista.mzsublimaciones.Dto.InsumoBaseResponse;
import com.analista.mzsublimaciones.Dto.InsumoConsumibleDto;
import com.analista.mzsublimaciones.Dto.ReposicionInsumoRequest;
import com.analista.mzsublimaciones.Model.CategoriaInsumo;
import com.analista.mzsublimaciones.Model.InsumoBase;
import com.analista.mzsublimaciones.Model.MovimientoStock;
import com.analista.mzsublimaciones.Model.Rol;
import com.analista.mzsublimaciones.Model.TipoMovimientoStock;
import com.analista.mzsublimaciones.Model.Usuario;
import com.analista.mzsublimaciones.Repository.InsumoBaseRepository;
import com.analista.mzsublimaciones.Repository.MovimientoStockRepository;
import com.analista.mzsublimaciones.Repository.UsuarioRepository;
import com.analista.mzsublimaciones.Service.InsumoBaseService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Unit test suite for {@link InsumoBaseService} following ATDD and AAA pattern.
 * Covers Acceptance Criteria CA-02, CA-03, CA-04 and Business Rules RN-01 to RN-04 of [M02].
 */
class InsumoBaseServiceTest {

    private InsumoBaseRepository insumoBaseRepository;
    private MovimientoStockRepository movimientoStockRepository;
    private UsuarioRepository usuarioRepository;
    private InsumoBaseService insumoBaseService;

    @BeforeEach
    void setUp() {
        insumoBaseRepository = mock(InsumoBaseRepository.class);
        movimientoStockRepository = mock(MovimientoStockRepository.class);
        usuarioRepository = mock(UsuarioRepository.class);
        insumoBaseService = new InsumoBaseService(
                insumoBaseRepository,
                movimientoStockRepository,
                usuarioRepository
        );
    }

    @Test
    @DisplayName("CA-02 / RN-01: Crea InsumoBase con costo unitario exacto en BigDecimal")
    void shouldCreateInsumoBaseWithBigDecimalCost_whenValidRequestProvided() {
        // ARRANGE
        InsumoBaseRequest request = new InsumoBaseRequest(
                "Remera Spun Blanca",
                CategoriaInsumo.TEXTIL_SUBLIMACION,
                "M",
                "Blanco",
                10,
                5,
                new BigDecimal("4500.00"),
                false,
                true
        );
        when(insumoBaseRepository.save(any(InsumoBase.class))).thenAnswer(invocation -> {
            InsumoBase saved = invocation.getArgument(0);
            saved.setId(1L);
            return saved;
        });

        // ACT
        InsumoBaseResponse response = insumoBaseService.crear(request);

        // ASSERT
        assertNotNull(response);
        assertEquals(1L, response.id());
        assertEquals("Remera Spun Blanca", response.nombre());
        assertEquals(new BigDecimal("4500.00"), response.costoUnitario());
        assertEquals(10, response.stockActual());
        assertTrue(response.activo());
    }

    @Test
    @DisplayName("CA-02: Registra reposición de stock con bloqueo pesimista y auditoría en MovimientoStock")
    void shouldRegisterReposicionAndAuditMovement_whenStockIsRestocked() {
        // ARRANGE
        InsumoBase insumo = crearInsumo(1L, "Remera Spun Blanca", CategoriaInsumo.TEXTIL_SUBLIMACION, 10, 5, false);
        Usuario admin = new Usuario("Admin", "admin@mzsublimaciones.com", "hash", Rol.ADMIN);
        admin.setId(100L);

        when(insumoBaseRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(insumo));
        when(insumoBaseRepository.save(any(InsumoBase.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(usuarioRepository.findByEmail("admin@mzsublimaciones.com")).thenReturn(Optional.of(admin));
        when(movimientoStockRepository.save(any(MovimientoStock.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ReposicionInsumoRequest request = new ReposicionInsumoRequest(15, "Compra mayorista proveedor");

        // ACT
        InsumoBaseResponse response = insumoBaseService.registrarReposicion(1L, request, "admin@mzsublimaciones.com");

        // ASSERT
        assertEquals(25, response.stockActual());
        ArgumentCaptor<MovimientoStock> movCaptor = ArgumentCaptor.forClass(MovimientoStock.class);
        verify(movimientoStockRepository).save(movCaptor.capture());
        MovimientoStock movement = movCaptor.getValue();
        assertEquals(TipoMovimientoStock.REPOSICION, movement.getTipo());
        assertEquals(15, movement.getCantidadDelta());
        assertEquals(25, movement.getStockResultante());
        assertEquals("Compra mayorista proveedor", movement.getMotivo());
        assertEquals(admin, movement.getUsuario());
    }

    @Test
    @DisplayName("CA-03 / RN-03: Empleado registra baja manual de consumible y persiste MovimientoStock BAJA_CONSUMIBLE")
    void shouldDeductStockAndSaveMovement_whenEmployeeLogsConsumableUsage() {
        // ARRANGE
        InsumoBase rolloDtf = crearInsumo(10L, "Rollo DTF 60cm", CategoriaInsumo.CONSUMIBLE, 3, 2, true);
        Usuario empleado = new Usuario("Empleado", "empleado@mzsublimaciones.com", "hash", Rol.EMPLEADO);
        empleado.setId(200L);

        when(insumoBaseRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(rolloDtf));
        when(insumoBaseRepository.save(any(InsumoBase.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(usuarioRepository.findByEmail("empleado@mzsublimaciones.com")).thenReturn(Optional.of(empleado));
        when(movimientoStockRepository.save(any(MovimientoStock.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ConsumoInsumoRequest request = new ConsumoInsumoRequest(1, "Inicio rollo nuevo en impresora");

        // ACT
        InsumoConsumibleDto result = insumoBaseService.registrarBajaConsumible(10L, request, "empleado@mzsublimaciones.com");

        // ASSERT
        assertEquals(2, result.stockActual());
        ArgumentCaptor<MovimientoStock> movCaptor = ArgumentCaptor.forClass(MovimientoStock.class);
        verify(movimientoStockRepository).save(movCaptor.capture());
        MovimientoStock movement = movCaptor.getValue();
        assertEquals(TipoMovimientoStock.BAJA_CONSUMIBLE, movement.getTipo());
        assertEquals(-1, movement.getCantidadDelta());
        assertEquals(2, movement.getStockResultante());
        assertEquals("Inicio rollo nuevo en impresora", movement.getMotivo());
        assertEquals(empleado, movement.getUsuario());
    }

    @Test
    @DisplayName("CA-03 / RN-03: Rechaza con 409 CONFLICT baja manual sobre insumo que no es consumible")
    void shouldThrowConflict_whenRegisteringConsumptionOnNonConsumableInsumo() {
        // ARRANGE
        InsumoBase remera = crearInsumo(5L, "Remera Algodón Negra", CategoriaInsumo.TEXTIL_DTF, 20, 5, false);
        when(insumoBaseRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(remera));

        ConsumoInsumoRequest request = new ConsumoInsumoRequest(1, "Uso interno");

        // ACT & ASSERT
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                insumoBaseService.registrarBajaConsumible(5L, request, "empleado@mzsublimaciones.com"));

        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals("El insumo no es un consumible habilitado para baja manual", ex.getReason());
        verify(movimientoStockRepository, never()).save(any(MovimientoStock.class));
    }

    @ParameterizedTest(name = "CA-03: Rechaza baja inválida con 400 ({2})")
    @CsvSource({
            "0, Resma abierta, La cantidad a descontar debe ser mayor a cero",
            "-2, Resma abierta, La cantidad a descontar debe ser mayor a cero",
            "1, '', El motivo del consumo es obligatorio"
    })
    @DisplayName("CA-03: Valida cantidad positiva y motivo obligatorio en baja de consumible")
    void shouldThrowBadRequest_whenConsumptionRequestIsInvalid(int cantidad, String motivo, String expectedMessage) {
        // ARRANGE
        ConsumoInsumoRequest request = new ConsumoInsumoRequest(cantidad, motivo);

        // ACT & ASSERT
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                insumoBaseService.registrarBajaConsumible(10L, request, "empleado@mzsublimaciones.com"));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertEquals(expectedMessage, ex.getReason());
        verifyNoInteractions(movimientoStockRepository);
    }

    @Test
    @DisplayName("CA-04 / RN-02 / RN-04: Separa alertas entre stock negativo (A Producir) y bajo mínimo inclusivo (<=)")
    void shouldClassifyNegativeAndLowStockSeparately_whenFetchingAlerts() {
        // ARRANGE
        InsumoBase negativo = crearInsumo(1L, "Remera Sublimada L", CategoriaInsumo.TEXTIL_SUBLIMACION, -3, 5, false);
        InsumoBase igualMinimo = crearInsumo(2L, "Taza Sublimable Blanca", CategoriaInsumo.TAZA, 5, 5, false);
        InsumoBase ceroEnMinimo = crearInsumo(3L, "Papel Sublimación A4", CategoriaInsumo.CONSUMIBLE, 0, 2, true);

        when(insumoBaseRepository.findByActivoTrueAndStockActualLessThanOrderByStockActualAsc(0))
                .thenReturn(List.of(negativo));
        when(insumoBaseRepository.findActivosBajoMinimo())
                .thenReturn(List.of(ceroEnMinimo, igualMinimo));

        // ACT
        AlertasStockResponse alertas = insumoBaseService.obtenerAlertas();

        // ASSERT
        assertEquals(1, alertas.requierenReposicion().size());
        assertEquals("Remera Sublimada L", alertas.requierenReposicion().get(0).nombre());
        assertEquals(2, alertas.bajoMinimo().size());
        assertTrue(alertas.bajoMinimo().stream().anyMatch(i -> i.nombre().equals("Taza Sublimable Blanca")));
        assertTrue(alertas.bajoMinimo().stream().anyMatch(i -> i.nombre().equals("Papel Sublimación A4")));
    }

    private InsumoBase crearInsumo(
            Long id,
            String nombre,
            CategoriaInsumo categoria,
            int stockActual,
            int stockMinimo,
            boolean esConsumible
    ) {
        InsumoBase insumo = new InsumoBase();
        insumo.setId(id);
        insumo.setNombre(nombre);
        insumo.setCategoria(categoria);
        insumo.setStockActual(stockActual);
        insumo.setStockMinimo(stockMinimo);
        insumo.setCostoUnitario(new BigDecimal("4500.00"));
        insumo.setEsConsumible(esConsumible);
        insumo.setActivo(true);
        return insumo;
    }
}
