import { apiRequest } from '@/api/client';
import type {
  ActualizarClienteRequest,
  AuthResponse,
  AuthSessionDto,
  CambiarPasswordRequest,
  CategoriaInsumo,
  CategoriaProducto,
  CheckoutPagoResponse,
  CheckoutPedidoTransferenciaRequest,
  CheckoutProRequest,
  CheckoutProResponse,
  ClienteDatosDto,
  ClienteDescargaDto,
  ConfiguracionPagoDto,
  CotizacionCarritoPublicaResponse,
  CotizacionCarritoRequest,
  InsumoVariantePublicaDto,
  LoginRequest,
  PedidoClienteDto,
  ProductoPublicDto,
  RegistroRequest,
  SaldoPreferenciaResponse,
  TarifaPublicaDto,
  TecnicaEstampado,
  TipoProducto,
} from '@/api/types';

export function loginApi(payload: LoginRequest): Promise<AuthResponse> {
  return apiRequest<AuthResponse>('/api/auth/login', {
    method: 'POST',
    body: JSON.stringify(payload),
    skipAuth: true,
  });
}

export function registerApi(payload: RegistroRequest): Promise<AuthResponse> {
  return apiRequest<AuthResponse>('/api/auth/registro', {
    method: 'POST',
    body: JSON.stringify(payload),
    skipAuth: true,
  });
}

export function fetchCurrentSession(tokenOverride?: string): Promise<AuthSessionDto> {
  return apiRequest<AuthSessionDto>('/api/auth/me', {
    headers: tokenOverride ? { Authorization: `Bearer ${tokenOverride}` } : undefined,
    skipAuth: Boolean(tokenOverride),
  });
}

export function logoutApi(): Promise<void> {
  return apiRequest<void>('/api/auth/logout', { method: 'POST' }).catch(() => undefined);
}

export function fetchProductosPublicos(params?: {
  categoria?: CategoriaProducto;
  tipo?: TipoProducto;
}): Promise<ProductoPublicDto[]> {
  const query = new URLSearchParams();
  if (params?.categoria) query.set('categoria', params.categoria);
  if (params?.tipo) query.set('tipo', params.tipo);
  const qs = query.toString();
  return apiRequest<ProductoPublicDto[]>(`/api/publico/productos${qs ? `?${qs}` : ''}`, {
    skipAuth: true,
  });
}

export function fetchInsumosDisponibles(
  categoria?: CategoriaInsumo
): Promise<InsumoVariantePublicaDto[]> {
  const qs = categoria ? `?categoria=${encodeURIComponent(categoria)}` : '';
  return apiRequest<InsumoVariantePublicaDto[]>(`/api/publico/insumos-disponibles${qs}`, {
    skipAuth: true,
  });
}

export function fetchTarifasPublicas(tecnica?: TecnicaEstampado): Promise<TarifaPublicaDto[]> {
  const qs = tecnica ? `?tecnica=${encodeURIComponent(tecnica)}` : '';
  return apiRequest<TarifaPublicaDto[]>(`/api/publico/tarifas${qs}`, {
    skipAuth: true,
  });
}

export function fetchConfiguracionPagoPublica(): Promise<ConfiguracionPagoDto> {
  return apiRequest<ConfiguracionPagoDto>('/api/publico/configuracion-pago', {
    skipAuth: true,
  });
}

export function cotizarCarritoApi(
  payload: CotizacionCarritoRequest
): Promise<CotizacionCarritoPublicaResponse> {
  return apiRequest<CotizacionCarritoPublicaResponse>('/api/publico/carrito/cotizar', {
    method: 'POST',
    body: JSON.stringify(payload),
    skipAuth: true,
  });
}

export function iniciarCheckoutMercadoPagoApi(
  payload: CheckoutProRequest
): Promise<CheckoutProResponse> {
  return apiRequest<CheckoutProResponse>('/api/publico/checkout/mercadopago', {
    method: 'POST',
    body: JSON.stringify(payload),
  });
}

export function registrarPedidoTransferenciaApi(
  payload: CheckoutPedidoTransferenciaRequest
): Promise<CheckoutPagoResponse> {
  return apiRequest<CheckoutPagoResponse>('/api/publico/pedidos', {
    method: 'POST',
    body: JSON.stringify(payload),
    skipAuth: true,
  });
}

export function fetchClienteDatosApi(): Promise<ClienteDatosDto> {
  return apiRequest<ClienteDatosDto>('/api/cliente/datos');
}

export function actualizarClienteDatosApi(
  payload: ActualizarClienteRequest
): Promise<ClienteDatosDto> {
  return apiRequest<ClienteDatosDto>('/api/cliente/datos', {
    method: 'PUT',
    body: JSON.stringify(payload),
  });
}

export function fetchClientePedidosApi(): Promise<PedidoClienteDto[]> {
  return apiRequest<PedidoClienteDto[]>('/api/cliente/pedidos');
}

export function fetchClienteDescargasApi(): Promise<ClienteDescargaDto[]> {
  return apiRequest<ClienteDescargaDto[]>('/api/cliente/descargas');
}

export function generarPreferenciaSaldoApi(
  pedidoId: number,
  mobileReturnUrl?: string | null
): Promise<SaldoPreferenciaResponse> {
  const qs = mobileReturnUrl
    ? `?mobileReturnUrl=${encodeURIComponent(mobileReturnUrl)}`
    : '';
  return apiRequest<SaldoPreferenciaResponse>(
    `/api/cliente/pedidos/${pedidoId}/saldo-preferencia${qs}`,
    { method: 'POST' }
  );
}

export function cambiarPasswordApi(
  payload: CambiarPasswordRequest
): Promise<{ mensaje: string }> {
  return apiRequest<{ mensaje: string }>('/api/cliente/password', {
    method: 'PUT',
    body: JSON.stringify(payload),
  });
}

export function eliminarCuentaApi(): Promise<{ mensaje: string }> {
  return apiRequest<{ mensaje: string }>('/api/cliente/cuenta', {
    method: 'DELETE',
  });
}
