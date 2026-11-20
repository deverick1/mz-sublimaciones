package com.analista.mzsublimaciones.Service;

import com.analista.mzsublimaciones.Dto.MpPagoDetalle;
import com.analista.mzsublimaciones.Dto.MpPreferenciaCreada;
import com.analista.mzsublimaciones.Dto.MpPreferenciaRequest;

/**
 * Puerto desacoplado de integración con Mercado Pago Checkout Pro (/checkout/preferences y /v1/payments/{id}).
 */
public interface MercadoPagoCheckoutProClient {

    MpPreferenciaCreada crearPreferencia(MpPreferenciaRequest request);

    MpPagoDetalle consultarPago(String mpPaymentId);
}
