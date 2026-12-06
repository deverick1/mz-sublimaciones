export type RolUsuario = 'ADMIN' | 'EMPLEADO' | 'CLIENTE';

export type TipoProducto = 'FISICO_LISO' | 'FISICO_PERSONALIZADO' | 'DIGITAL_PACK';
export type CategoriaProducto = 'TEXTIL' | 'TAZA' | 'DIGITAL';
export type TecnicaEstampado = 'SUBLIMACION' | 'DTF' | 'NONE';
export type CategoriaInsumo = 'TEXTIL_SUBLIMACION' | 'TEXTIL_DTF' | 'TAZA' | 'CONSUMIBLE';
export type CaraDiseno = 'UNICA' | 'FRENTE' | 'ESPALDA';
export type ModoCatalogo = 'PERSONALIZAR' | 'BASICOS' | 'TAZAS' | 'DISENOS_LISTOS';
export type TramoSublimacion =
  | 'NINGUNO'
  | 'TRAMO_1_MINORISTA'
  | 'TRAMO_2_SEMI_MAYORISTA'
  | 'TRAMO_3_MAYORISTA';
export type TipoPago = 'SENA_50' | 'TOTAL_100' | 'SALDO_RESTANTE';
export type FormaEntrega = 'RETIRO' | 'ENVIO' | 'DIGITAL';
export type EstadoPagoRetorno = 'aprobado' | 'pendiente' | 'rechazado';

export interface AuthResponse {
  token: string;
  nombre: string;
  rol: RolUsuario;
}

export interface AuthSessionDto {
  id: number;
  nombre: string;
  email: string;
  rol: RolUsuario;
  activo: boolean;
}

export interface LoginRequest {
  email: string;
  password: string;
}

export interface RegistroRequest {
  nombre: string;
  apellido: string;
  email: string;
  telefono: string;
  password: string;
}

export interface ProductoPublicDto {
  id: number;
  nombre: string;
  precio: number | null;
  precioMayorista: number | null;
  cantidadMinimaMayorista: number | null;
  categoria: string | null;
  etiqueta: string | null;
  talles: string[] | null;
  personalizable: boolean | null;
  basico: boolean | null;
  disenoListo: boolean | null;
  remera: boolean | null;
  taza: boolean | null;
  descripcion: string | null;
  stock: number | null;
  foto: string | null;
  fotosPorColor: Record<string, string> | null;
  tipo: TipoProducto | null;
  categoriaComercial: CategoriaProducto | null;
  tecnicaDefault: TecnicaEstampado | null;
  precioFijo: number | null;
  imagenPortadaUrl: string | null;
  insumoBaseId: number | null;
  disponibleBajoProduccion: boolean | null;
}

export interface InsumoVariantePublicaDto {
  id: number;
  nombre: string;
  categoria: CategoriaInsumo;
  talle: string | null;
  color: string | null;
  disponibleBajoProduccion: boolean;
}

export interface TarifaPublicaDto {
  id: number;
  tecnica: TecnicaEstampado;
  nombreEstampa: string;
  medidaCm: string | null;
  entranPorMetro: number | null;
  precioTramo1: number;
  precioTramo2: number | null;
  precioTramo3: number | null;
}

export interface ConfiguracionPagoDto {
  titular: string;
  alias: string;
  cbu: string;
  banco: string;
  whatsappComprobante: string;
  instruccionesExtra: string;
}

export interface CheckoutArchivoItem {
  cara: CaraDiseno;
  storageKey: string;
  nombreOriginal: string;
  contentType: string | null;
  tamanoBytes: number | null;
  posXPct?: number | null;
  posYPct?: number | null;
  anguloGrados?: number | null;
  anchoCm?: number | null;
  altoCm?: number | null;
  dpiCalculado?: number | null;
  localPreviewUri?: string | null;
}

export interface CotizacionItemRequest {
  productoId: number;
  tarifaEstampadoId: number | null;
  insumoBaseId: number | null;
  tecnica: TecnicaEstampado | null;
  cantidad: number;
  talle: string | null;
  color: string | null;
}

export interface CotizacionCarritoRequest {
  items: CotizacionItemRequest[];
}

export interface CotizacionItemPublicoDto {
  productoId: number;
  nombreProducto: string;
  tipoProducto: TipoProducto;
  categoriaComercial: CategoriaProducto;
  tecnicaAplicada: TecnicaEstampado | null;
  tarifaEstampadoId: number | null;
  nombreEstampa: string | null;
  medidaCm: string | null;
  insumoBaseId: number | null;
  talle: string | null;
  color: string | null;
  cantidad: number;
  acumulaSublimacion: boolean;
  requiereDosCaras: boolean;
  precioListaUnitario: number;
  precioUnitarioAplicado: number;
  ahorroLinea: number;
  subtotal: number;
  disponibleBajoProduccion: boolean;
  mayoristaAplicado?: boolean;
  cantidadMinimaMayorista?: number | null;
  cantidadAcumuladaProducto?: number;
  faltanParaMayorista?: number;
  precioMayoristaBase?: number | null;
}

export interface CotizacionCarritoPublicaResponse {
  items: CotizacionItemPublicoDto[];
  cantidadTotalUnidades: number;
  cantidadSublimacionTotal: number;
  tramoSublimacionAplicado: TramoSublimacion;
  faltanParaSiguienteTramo: number;
  siguienteTramoSublimacion: TramoSublimacion | null;
  mensajeProgresoSublimacion: string | null;
  ahorroTotalSublimacion: number;
  total: number;
  montoSena50: number;
  saldoRestanteConSena50: number;
}

export interface CheckoutArchivoRequestPayload {
  cara: CaraDiseno;
  storageKey: string;
  nombreOriginal: string;
  contentType: string | null;
  tamanoBytes: number | null;
  posXPct: number | null;
  posYPct: number | null;
  anguloGrados: number | null;
  anchoCm: number | null;
  altoCm: number | null;
  dpiCalculado: number | null;
}

export interface CheckoutProItemRequest {
  productoId: number;
  tarifaEstampadoId: number | null;
  insumoBaseId: number | null;
  tecnica: TecnicaEstampado | null;
  cantidad: number;
  talle: string | null;
  color: string | null;
  notasDiseno: string | null;
  archivos: CheckoutArchivoRequestPayload[];
}

export interface CheckoutProRequest {
  tipoPago: TipoPago;
  formaEntrega: FormaEntrega;
  direccionEntrega: string | null;
  notas: string | null;
  items: CheckoutProItemRequest[];
  mobileReturnUrl: string | null;
}

export interface CheckoutProResponse {
  pedidoId: number;
  codigo: string;
  estadoV3: string;
  total: number;
  montoACobrar: number;
  tipoPago: TipoPago;
  preferenceId: string;
  initPoint: string;
}

export interface CheckoutTransferenciaDiseno {
  archivoClave: string;
  archivoNombre: string;
  notas: string;
}

export interface CheckoutTransferenciaUnidad {
  archivoClave: string | null;
  archivoNombre: string | null;
  notas: string;
  disenos: CheckoutTransferenciaDiseno[];
}

export interface CheckoutTransferenciaItem {
  productoId: number;
  cantidad: number;
  talle: string | null;
  color: string | null;
  notas: string;
  unidades: CheckoutTransferenciaUnidad[];
}

export interface CheckoutPedidoTransferenciaRequest {
  nombre: string;
  telefono: string;
  email: string;
  formaEntrega: 'retiro' | 'envio' | 'digital';
  direccionEntrega: string;
  notas: string;
  metodoPago: 'transferencia';
  tipoCobro: 'total' | 'senia';
  items: CheckoutTransferenciaItem[];
}

export interface CheckoutPagoResponse {
  pedidoId: number;
  estado: string;
  cantidadItems: number;
  total: number;
  montoACobrar: number;
  metodoPago: string;
  initPoint: string | null;
  instruccionesTransferencia: string | null;
}

export interface ClienteDatosDto {
  id: number;
  nombre: string | null;
  apellido: string | null;
  telefono: string | null;
  direccion: string | null;
  email: string | null;
  fechaAlta: string | null;
}

export interface ActualizarClienteRequest {
  nombre: string;
  apellido: string;
  telefono: string;
  direccion: string;
}

export interface PedidoClienteDto {
  id: number;
  codigo?: string | null;
  detalle?: string | null;
  cantidad?: number | null;
  monto?: number | null;
  totalDecimal?: number | null;
  montoPagado?: number | null;
  saldoPendiente?: number | null;
  saldoRestante?: number | null;
  estado?: string | null;
  estadoV3?: string | null;
  estadoFinanciero?: string | null;
  pagado?: boolean | null;
  formaEntrega?: string | null;
  direccionEntrega?: string | null;
  fechaCreacion?: string | null;
  fechaEntrega?: string | null;
  notas?: string | null;
}

export interface ClienteDescargaDto {
  detalleId: number;
  pedidoId: number;
  productoId: number;
  nombrePack: string;
  imagenPortadaUrl: string | null;
  archivoNombre: string | null;
  archivoTamanoBytes: number | null;
  estadoPedido: string | null;
  totalPedido: number | null;
  saldoPendiente: number | null;
  descargaHabilitada: boolean;
  descargaUrl: string;
  descargasRealizadas: number;
}

export interface SaldoPreferenciaResponse {
  pedidoId: number;
  codigo: string | null;
  saldoPendiente: number;
  preferenceId: string;
  initPoint: string;
}

export interface CambiarPasswordRequest {
  actual: string;
  nueva: string;
}
