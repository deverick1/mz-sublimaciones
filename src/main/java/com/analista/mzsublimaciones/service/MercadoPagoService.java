
package com.analista.mzsublimaciones.service;

import com.analista.mzsublimaciones.model.Pedido;
import com.analista.mzsublimaciones.repository.PedidoRepository;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class MercadoPagoService {

    private final RestClient restClient;
    private final String accessToken;
    private final PedidoRepository pedidoRepository;

    public MercadoPagoService(
            RestClient.Builder restClientBuilder,
            PedidoRepository pedidoRepository,
            @Value("${MERCADOPAGO_ACCESS_TOKEN:}") String accessToken
    ) {
        this.restClient = restClientBuilder
                .baseUrl("https://api.mercadopago.com")
                .build();

        this.pedidoRepository = pedidoRepository;
        this.accessToken = accessToken;
    }

    public record OrdenCreada(String orderId, String checkoutUrl) {}

    // Se conserva por compatibilidad con llamadas existentes.
    public String crearPreferencia(int pedidoId, double total) {
        return crearOrder(pedidoId, total, null).checkoutUrl();
    }

    @Transactional
    public OrdenCreada crearOrder(
            int pedidoId,
            double total,
            String email
    ) {
        validarCredenciales();

        if (pedidoId <= 0 || !Double.isFinite(total) || total <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El pedido o el importe no son válidos."
            );
        }

        Pedido pedido = pedidoRepository.findById(pedidoId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "No se encontró el pedido."
                ));

        if (pedido.isPagado()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "El pedido ya figura como pagado."
            );
        }

        if (pedido.getMercadoPagoOrderId() != null
                && !pedido.getMercadoPagoOrderId().isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "El pedido ya tiene una orden de Mercado Pago."
            );
        }

        BigDecimal importe = BigDecimal.valueOf(total)
                .setScale(2, RoundingMode.HALF_UP);

        Map<String, Object> item = Map.of(
                "title", "Pedido MZ Sublimaciones #" + pedidoId,
                "quantity", 1,
                "unit_price", importe.toPlainString()
        );

        Map<String, Object> payer =
                email != null && !email.isBlank()
                        ? Map.of("email", email.trim())
                        : Map.of();

        Map<String, Object> body = Map.of(
                "type", "online",
                "processing_mode", "manual",
                "total_amount", importe.toPlainString(),
                "external_reference", String.valueOf(pedidoId),
                "description", "Pedido MZ Sublimaciones #" + pedidoId,
                "items", List.of(item),
                "payer", payer
        );

        try {
            Map<?, ?> respuesta = restClient.post()
                    .uri("/v1/orders")
                    .header(
                            HttpHeaders.AUTHORIZATION,
                            "Bearer " + accessToken
                    )
                    .header(
                            "X-Idempotency-Key",
                            UUID.randomUUID().toString()
                    )
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(Map.class);

            if (respuesta == null
                    || !(respuesta.get("id") instanceof String orderId)
                    || orderId.isBlank()
                    || !(respuesta.get("checkout_url")
                    instanceof String checkoutUrl)
                    || checkoutUrl.isBlank()) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "Mercado Pago no devolvió el ID de la orden y la URL de checkout."
                );
            }

            pedido.setMercadoPagoOrderId(orderId);
            pedidoRepository.save(pedido);

            return new OrdenCreada(orderId, checkoutUrl);

        } catch (RestClientException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "No se pudo crear la orden de Mercado Pago. "
                            + "Verificá las credenciales y los datos del pedido."
            );
        }
    }

    /**
     * Consulta la orden directamente en Mercado Pago.
     * Este método no marca el pedido como pagado.
     */
    public Map<?, ?> consultarOrden(String orderId) {
        validarCredenciales();

        if (orderId == null || orderId.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El ID de la orden es obligatorio."
            );
        }

        try {
            Map<?, ?> respuesta = restClient.get()
                    .uri("/v1/orders/{id}", orderId)
                    .header(
                            HttpHeaders.AUTHORIZATION,
                            "Bearer " + accessToken
                    )
                    .retrieve()
                    .body(Map.class);

            if (respuesta == null) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "Mercado Pago devolvió una respuesta vacía."
                );
            }

            return respuesta;

        } catch (RestClientException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "No se pudo consultar la orden en Mercado Pago."
            );
        }
    }

    private void validarCredenciales() {
        if (accessToken == null || accessToken.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Falta configurar el Access Token de Mercado Pago."
            );
        }
    }
}
