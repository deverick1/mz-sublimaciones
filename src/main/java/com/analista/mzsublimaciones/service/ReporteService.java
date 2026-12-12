package com.analista.mzsublimaciones.service;

import com.analista.mzsublimaciones.dto.response.ReporteFinancieroDto;
import com.analista.mzsublimaciones.dto.response.ReporteFinancieroDto.PeriodoVentaDto;
import com.analista.mzsublimaciones.model.Pago;
import com.analista.mzsublimaciones.model.Pedido;
import com.analista.mzsublimaciones.repository.PagoRepository;
import com.analista.mzsublimaciones.repository.PedidoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class ReporteService {

    private final PagoRepository pagoRepository;
    private final PedidoRepository pedidoRepository;

    public ReporteService(PagoRepository pagoRepository, PedidoRepository pedidoRepository) {
        this.pagoRepository = pagoRepository;
        this.pedidoRepository = pedidoRepository;
    }

    @Transactional(readOnly = true)
    public ReporteFinancieroDto generarReporteFinanciero() {
        List<Pago> pagos = pagoRepository.findAll();
        List<Pedido> pedidos = pedidoRepository.findAll();

        double totalIngresos = pagos.stream()
                .mapToDouble(Pago::getMonto)
                .sum();

        // Señas: pagos realizados sobre pedidos con saldo restante > 0
        double totalSenias = pagos.stream()
                .filter(p -> p.getPedido() != null && p.getPedido().getSaldoRestante() > 0)
                .mapToDouble(Pago::getMonto)
                .sum();

        // Saldos pendientes: pedidos en curso (excluyendo cancelados y sesiones web iniciales pendientes de pago)
        double totalPendiente = pedidos.stream()
                .filter(p -> !"cancelado".equalsIgnoreCase(p.getEstado()) && !"pendiente_pago".equalsIgnoreCase(p.getEstado()))
                .mapToDouble(Pedido::getSaldoRestante)
                .sum();

        double totalFacturado = pedidos.stream()
                .filter(p -> !"cancelado".equalsIgnoreCase(p.getEstado()) && !"pendiente_pago".equalsIgnoreCase(p.getEstado()))
                .mapToDouble(Pedido::getMonto)
                .sum();

        // Desglose por método de pago
        Map<String, Double> cobrosPorMetodo = new LinkedHashMap<>();
        for (Pago p : pagos) {
            String metodo = p.getMetodo() != null && !p.getMetodo().isBlank() ? p.getMetodo() : "Otro";
            cobrosPorMetodo.merge(metodo, p.getMonto(), Double::sum);
        }

        // Redondear valores de cobros por método
        cobrosPorMetodo.replaceAll((k, v) -> redondear(v));

        LocalDate hoy = LocalDate.now();
        Locale esLocale = Locale.forLanguageTag("es");

        // Ventas diarias: últimos 7 días
        List<PeriodoVentaDto> ventasDiarias = new ArrayList<>();
        DateTimeFormatter diaFmt = DateTimeFormatter.ofPattern("dd/MM");
        for (int i = 6; i >= 0; i--) {
            LocalDate fecha = hoy.minusDays(i);
            double sumaDia = pagos.stream()
                    .filter(p -> p.getFecha() != null && p.getFecha().isEqual(fecha))
                    .mapToDouble(Pago::getMonto)
                    .sum();
            String diaSemana = fecha.getDayOfWeek().getDisplayName(TextStyle.SHORT, esLocale);
            ventasDiarias.add(new PeriodoVentaDto(diaSemana + " " + fecha.format(diaFmt), redondear(sumaDia)));
        }

        // Ventas semanales: últimas 4 semanas
        List<PeriodoVentaDto> ventasSemanales = new ArrayList<>();
        for (int i = 3; i >= 0; i--) {
            LocalDate inicioSemana = hoy.minusDays((i + 1) * 7L);
            LocalDate finSemana = hoy.minusDays(i * 7L);
            double sumaSemana = pagos.stream()
                    .filter(p -> p.getFecha() != null && !p.getFecha().isBefore(inicioSemana) && p.getFecha().isBefore(finSemana))
                    .mapToDouble(Pago::getMonto)
                    .sum();
            String label = i == 0 ? "Esta semana" : "Hace " + i + (i == 1 ? " sem." : " sem.");
            ventasSemanales.add(new PeriodoVentaDto(label, redondear(sumaSemana)));
        }

        // Ventas mensuales: meses del año actual
        List<PeriodoVentaDto> ventasMensuales = new ArrayList<>();
        int anioActual = hoy.getYear();
        for (int mes = 1; mes <= 12; mes++) {
            final int mesActual = mes;
            double sumaMes = pagos.stream()
                    .filter(p -> p.getFecha() != null && p.getFecha().getYear() == anioActual && p.getFecha().getMonthValue() == mesActual)
                    .mapToDouble(Pago::getMonto)
                    .sum();
            String mesNombre = LocalDate.of(anioActual, mes, 1).getMonth().getDisplayName(TextStyle.SHORT, esLocale);
            ventasMensuales.add(new PeriodoVentaDto(mesNombre, redondear(sumaMes)));
        }

        return new ReporteFinancieroDto(
                redondear(totalIngresos),
                redondear(totalSenias),
                redondear(totalPendiente),
                redondear(totalFacturado),
                cobrosPorMetodo,
                ventasDiarias,
                ventasSemanales,
                ventasMensuales
        );
    }

    private double redondear(double valor) {
        return Math.round(valor * 100.0) / 100.0;
    }
}
