package com.analista.mzsublimaciones.service;

import com.analista.mzsublimaciones.dto.response.MpPagoDetalle;
import com.analista.mzsublimaciones.dto.response.MpPreferenciaCreada;
import com.analista.mzsublimaciones.dto.request.MpPreferenciaRequest;

/**
 * Puerto desacoplado de integración con Mercado Pago Checkout Pro (/checkout/preferences y /v1/payments/{id}).
 */
public interface MercadoPagoCheckoutProClient {

    MpPreferenciaCreada crearPreferencia(MpPreferenciaRequest request);

    MpPagoDetalle consultarPago(String mpPaymentId);
}
