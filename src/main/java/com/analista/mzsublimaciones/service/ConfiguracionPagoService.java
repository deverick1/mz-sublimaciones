package com.analista.mzsublimaciones.service;

import com.analista.mzsublimaciones.dto.response.ConfiguracionPagoDto;
import com.analista.mzsublimaciones.dto.request.ConfiguracionPagoRequest;
import com.analista.mzsublimaciones.model.ConfiguracionPago;
import com.analista.mzsublimaciones.repository.ConfiguracionPagoRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;

@Service
public class ConfiguracionPagoService {

    public static final long CONFIG_ID = 1L;
    private static final String DEFAULT_TITULAR = "MZ Sublimaciones (Alexis Marangoni)";
    private static final String DEFAULT_ALIAS = "MZ.SUBLIMACIONES.MP";
    private static final String DEFAULT_CBU = "0000003100010002000300";
    private static final String DEFAULT_BANCO = "Mercado Pago / Banco del Chaco";
    private static final String DEFAULT_WHATSAPP = "5493624941616";
    private static final String DEFAULT_INSTRUCCIONES = "Al confirmar te damos el enlace directo para enviar el comprobante por WhatsApp.";

    private final ConfiguracionPagoRepository repository;

    public ConfiguracionPagoService(ConfiguracionPagoRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public ConfiguracionPagoDto obtenerConfiguracion() {
        return repository.findById(CONFIG_ID)
                .map(this::toDto)
                .orElseGet(this::defaultDto);
    }

    @Transactional
    public ConfiguracionPagoDto actualizar(ConfiguracionPagoRequest request) {
        if (request == null) {
            throw badRequest("Los datos de pago son obligatorios");
        }
        String titular = limpiarRequerido(request.titular(), 140, "El titular es obligatorio");
        String alias = limpiarRequerido(request.alias(), 100, "El Alias es obligatorio");
        String cbu = limpiarRequerido(request.cbu(), 40, "El CBU / CVU es obligatorio");
        if (cbu.length() < 6) {
            throw badRequest("El CBU / CVU debe tener al menos 6 caracteres");
        }
        String banco = limpiarRequerido(request.banco(), 120, "La entidad bancaria o billetera es obligatoria");

        String rawWhatsapp = request.whatsappComprobante() == null ? "" : request.whatsappComprobante();
        String whatsappDigitos = rawWhatsapp.replaceAll("\\D", "");
        if (whatsappDigitos.length() < 8 || whatsappDigitos.length() > 20) {
            throw badRequest("El WhatsApp de comprobantes debe tener entre 8 y 20 dígitos");
        }

        String instrucciones = request.instruccionesExtra() == null ? "" : request.instruccionesExtra().trim();
        if (instrucciones.length() > 400) {
            throw badRequest("Las instrucciones no pueden superar los 400 caracteres");
        }

        ConfiguracionPago entidad = repository.findById(CONFIG_ID).orElseGet(() -> {
            ConfiguracionPago nueva = new ConfiguracionPago();
            nueva.setId(CONFIG_ID);
            return nueva;
        });

        entidad.setTitular(titular);
        entidad.setAlias(alias);
        entidad.setCbu(cbu);
        entidad.setBanco(banco);
        entidad.setWhatsappComprobante(whatsappDigitos);
        entidad.setInstruccionesExtra(instrucciones.isEmpty() ? DEFAULT_INSTRUCCIONES : instrucciones);
        entidad.setActualizadoEn(LocalDateTime.now());

        return toDto(repository.save(entidad));
    }

    @Transactional(readOnly = true)
    public String construirInstruccionesTransferencia(int pedidoId) {
        ConfiguracionPagoDto cfg = obtenerConfiguracion();
        return "CBU: " + cfg.cbu()
                + " | Alias: " + cfg.alias()
                + " | Titular: " + cfg.titular()
                + " | Banco: " + cfg.banco()
                + ". Envianos el comprobante por WhatsApp indicando el pedido #" + pedidoId;
    }

    private String limpiarRequerido(String raw, int maxLen, String mensajeError) {
        String clean = raw == null ? "" : raw.trim();
        if (clean.isEmpty()) {
            throw badRequest(mensajeError);
        }
        if (clean.length() > maxLen) {
            throw badRequest("El valor ingresado supera el máximo de " + maxLen + " caracteres");
        }
        return clean;
    }

    private ConfiguracionPagoDto toDto(ConfiguracionPago c) {
        return new ConfiguracionPagoDto(
                c.getTitular(),
                c.getAlias(),
                c.getCbu(),
                c.getBanco(),
                c.getWhatsappComprobante(),
                c.getInstruccionesExtra()
        );
    }

    private ConfiguracionPagoDto defaultDto() {
        return new ConfiguracionPagoDto(
                DEFAULT_TITULAR,
                DEFAULT_ALIAS,
                DEFAULT_CBU,
                DEFAULT_BANCO,
                DEFAULT_WHATSAPP,
                DEFAULT_INSTRUCCIONES
        );
    }

    private ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
