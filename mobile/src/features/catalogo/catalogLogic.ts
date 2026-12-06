import type {
  CategoriaProducto,
  InsumoVariantePublicaDto,
  ModoCatalogo,
  ProductoPublicDto,
  TecnicaEstampado,
  TipoProducto,
} from '@/api/types';

export interface ProductCardModel {
  id: number;
  name: string;
  cat: 'insumo' | 'general';
  etiqueta: string;
  etiquetaSlug: string;
  talles: string[];
  icon: 'shirt' | 'mug' | 'paper';
  price: number;
  precioFijo: number | null;
  precioMayorista: number | null;
  cantidadMinimaMayorista: number | null;
  desc: string;
  photo: string | null;
  fotosPorColor: Record<string, string>;
  tipo: TipoProducto;
  categoriaComercial: CategoriaProducto;
  tecnicaDefault: TecnicaEstampado;
  insumoBaseId: number | null;
  disponibleBajoProduccion: boolean;
  personalizable: boolean;
  basico: boolean;
  disenoListo: boolean;
  remera: boolean;
  taza: boolean;
}

export interface CatalogFilterChip {
  slug: string;
  label: string;
  count: number;
}

export interface DetalleComportamiento {
  mostrarTecnica: boolean;
  mostrarVariantes: boolean;
  irAEditor: boolean;
  textoBoton: string;
  tipoCarrito: TipoProducto;
  tecnicaInicial: TecnicaEstampado;
  sinEstampa: boolean;
}

export interface CatalogModeMeta {
  modo: ModoCatalogo;
  titulo: string;
  subtitulo: string;
  permitePersonalizar: boolean;
}

export const CATALOG_MODES_META: Record<ModoCatalogo, CatalogModeMeta> = {
  PERSONALIZAR: {
    modo: 'PERSONALIZAR',
    titulo: 'Personalizar',
    subtitulo: 'Elegí la prenda o taza, subí tu diseño y mirá cómo queda antes de pedir.',
    permitePersonalizar: true,
  },
  BASICOS: {
    modo: 'BASICOS',
    titulo: 'Básicos',
    subtitulo: 'Prendas lisas, sin estampa. Elegí color y talle para comprar directo.',
    permitePersonalizar: false,
  },
  TAZAS: {
    modo: 'TAZAS',
    titulo: 'Tazas',
    subtitulo: 'Tazas, vasos y rígidos sin estampa. Elegí el modelo y agregalo al carrito.',
    permitePersonalizar: false,
  },
  DISENOS_LISTOS: {
    modo: 'DISENOS_LISTOS',
    titulo: 'Diseños listos',
    subtitulo: 'Prendas ya estampadas, papelería y packs digitales listos para comprar.',
    permitePersonalizar: false,
  },
};

export const CATALOG_MODE_ORDER: ModoCatalogo[] = [
  'PERSONALIZAR',
  'BASICOS',
  'TAZAS',
  'DISENOS_LISTOS',
];

export function normalizarEtiquetaSlug(texto?: string | null): string {
  const slug = String(texto ?? '')
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .trim()
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, '-')
    .replace(/^-+|-+$/g, '');
  return slug || 'otros';
}

export function resolverEtiquetaProducto(product: Partial<ProductoPublicDto>): string {
  const explicit = String(product.etiqueta ?? '').trim();
  if (explicit) return explicit;
  const nameLower = String(product.nombre ?? '').toLowerCase();
  if (product.taza === true || product.categoriaComercial === 'TAZA' || nameLower.includes('taza')) {
    return 'Taza';
  }
  if (
    product.disenoListo === true ||
    product.tipo === 'DIGITAL_PACK' ||
    product.categoriaComercial === 'DIGITAL'
  ) {
    return 'Pack digital';
  }
  if (product.remera === true || nameLower.includes('remera')) {
    return 'Remera';
  }
  if (nameLower.includes('campera')) return 'Campera';
  if (nameLower.includes('buzo')) return 'Buzo';
  if (nameLower.includes('gorra')) return 'Gorra';
  return 'Otros';
}

export function toProductCardModel(product: ProductoPublicDto): ProductCardModel {
  const personalizable = product.personalizable === true;
  const basico = product.basico === true;
  const disenoListo = product.disenoListo === true;
  const nameLower = String(product.nombre ?? '').toLowerCase();
  const etiqueta = resolverEtiquetaProducto(product);
  const etiquetaSlug = normalizarEtiquetaSlug(etiqueta);
  const taza =
    product.taza === true || product.categoriaComercial === 'TAZA' || nameLower.includes('taza');
  const remera =
    !taza &&
    (product.remera === true || etiquetaSlug === 'remera' || nameLower.includes('remera'));

  const categoryName = String(product.categoria ?? '').trim().toLowerCase();
  const isInsumo = categoryName === 'insumo' || categoryName === 'blancos' || categoryName === 'blanco';
  const isPersonalizableProduct = personalizable || basico || isInsumo;
  const cat: 'insumo' | 'general' = isPersonalizableProduct ? 'insumo' : 'general';

  const tipo: TipoProducto =
    product.tipo ??
    (disenoListo ? 'DIGITAL_PACK' : isPersonalizableProduct ? 'FISICO_PERSONALIZADO' : 'FISICO_LISO');
  const categoriaComercial: CategoriaProducto =
    product.categoriaComercial ?? (taza ? 'TAZA' : disenoListo ? 'DIGITAL' : 'TEXTIL');
  const tecnicaDefault: TecnicaEstampado =
    product.tecnicaDefault ?? (isPersonalizableProduct && !taza ? 'SUBLIMACION' : 'NONE');

  return {
    id: Number(product.id),
    name: product.nombre || 'Producto sin nombre',
    cat,
    etiqueta,
    etiquetaSlug,
    talles: Array.isArray(product.talles)
      ? product.talles.map((t) => String(t ?? '').trim()).filter(Boolean)
      : [],
    icon: remera ? 'shirt' : taza ? 'mug' : 'paper',
    price: Number(product.precioFijo != null ? product.precioFijo : product.precio ?? 0),
    precioFijo: product.precioFijo != null ? Number(product.precioFijo) : null,
    precioMayorista:
      product.precioMayorista != null && Number(product.precioMayorista) > 0
        ? Number(product.precioMayorista)
        : null,
    cantidadMinimaMayorista:
      product.cantidadMinimaMayorista != null && Number(product.cantidadMinimaMayorista) >= 1
        ? Math.round(Number(product.cantidadMinimaMayorista))
        : null,
    desc: product.descripcion || 'Producto disponible para pedir.',
    photo: product.imagenPortadaUrl || product.foto || null,
    fotosPorColor: product.fotosPorColor ?? {},
    tipo,
    categoriaComercial,
    tecnicaDefault,
    insumoBaseId: product.insumoBaseId != null ? Number(product.insumoBaseId) : null,
    disponibleBajoProduccion: product.disponibleBajoProduccion === true,
    personalizable,
    basico,
    disenoListo,
    remera,
    taza,
  };
}

export function filtrarProductosPorModo(
  productos: ProductCardModel[],
  modo: ModoCatalogo
): ProductCardModel[] {
  if (modo === 'PERSONALIZAR') {
    return productos.filter((p) => p.personalizable === true);
  }
  if (modo === 'BASICOS') {
    return productos.filter(
      (p) =>
        (p.basico === true || p.tipo === 'FISICO_LISO') &&
        !p.taza &&
        p.categoriaComercial !== 'TAZA' &&
        p.tipo !== 'DIGITAL_PACK'
    );
  }
  if (modo === 'TAZAS') {
    return productos.filter(
      (p) =>
        (p.taza === true || p.categoriaComercial === 'TAZA') &&
        p.disenoListo !== true &&
        p.tipo !== 'DIGITAL_PACK'
    );
  }
  return productos.filter(
    (p) => p.disenoListo === true || p.tipo === 'DIGITAL_PACK' || (!p.personalizable && !p.basico && !p.taza)
  );
}

export function construirFiltrosDinamicos(productos: ProductCardModel[]): CatalogFilterChip[] {
  const mapa = new Map<string, CatalogFilterChip>();

  for (const p of productos) {
    const label = p.etiqueta || 'Otros';
    const slug = p.etiquetaSlug || normalizarEtiquetaSlug(label);
    const existing = mapa.get(slug);
    if (existing) {
      existing.count += 1;
    } else {
      mapa.set(slug, { slug, label, count: 1 });
    }
  }

  const ordenados = Array.from(mapa.values()).sort((a, b) =>
    a.label.localeCompare(b.label, 'es', { sensitivity: 'base' })
  );

  return [{ slug: 'todos', label: 'Todos', count: productos.length }, ...ordenados];
}

export function resolverTallesProducto(product: ProductCardModel): string[] {
  const vistos = new Set<string>();
  const resultado: string[] = [];
  for (const raw of product.talles) {
    const limpio = String(raw ?? '').trim();
    if (!limpio) continue;
    const clave = limpio.toLowerCase();
    if (vistos.has(clave)) continue;
    vistos.add(clave);
    resultado.push(limpio);
  }
  return resultado;
}

export function isTextilPersonalizable(product: ProductCardModel): boolean {
  if (product.tipo === 'DIGITAL_PACK') return false;
  if (product.tipo === 'FISICO_PERSONALIZADO' && product.categoriaComercial === 'TEXTIL') {
    return true;
  }
  const esRemera = product.remera || product.name.toLowerCase().includes('remera');
  return Boolean((product.personalizable || product.basico || product.cat === 'insumo') && esRemera);
}

export function resolverComportamientoDetalle(
  product: ProductCardModel,
  modo: ModoCatalogo
): DetalleComportamiento {
  const allow = CATALOG_MODES_META[modo].permitePersonalizar;
  const esDigital = product.tipo === 'DIGITAL_PACK';
  const esTextilPers = allow && isTextilPersonalizable(product);
  const irAEditor =
    allow &&
    !esDigital &&
    product.tipo !== 'FISICO_LISO' &&
    (product.tipo === 'FISICO_PERSONALIZADO' || product.personalizable || product.cat === 'insumo');
  const mostrarTecnica = esTextilPers;
  const mostrarVariantes = !esDigital;
  const textoBoton = irAEditor ? 'Diseñar prenda en el Editor' : 'Agregar al carrito';
  const tipoCarrito: TipoProducto = esDigital
    ? 'DIGITAL_PACK'
    : irAEditor
      ? product.tipo
      : 'FISICO_LISO';
  const tecnicaInicial: TecnicaEstampado = mostrarTecnica
    ? product.tecnicaDefault === 'DTF'
      ? 'DTF'
      : 'SUBLIMACION'
    : 'NONE';
  const sinEstampa =
    !allow && !esDigital && (product.basico || product.taza || product.tipo === 'FISICO_LISO');

  return {
    mostrarTecnica,
    mostrarVariantes,
    irAEditor,
    textoBoton,
    tipoCarrito,
    tecnicaInicial,
    sinEstampa,
  };
}

export function resolverColoresDisponibles(
  product: ProductCardModel,
  tecnica: TecnicaEstampado,
  insumos: InsumoVariantePublicaDto[]
): string[] {
  const customVariants = Object.keys(product.fotosPorColor ?? {})
    .map((k) => k.trim())
    .filter(Boolean);
  if (customVariants.length > 0) {
    return customVariants;
  }

  const esTaza = product.taza || product.categoriaComercial === 'TAZA';
  const esRemera = !esTaza && (product.remera || product.categoriaComercial === 'TEXTIL');

  let variantesBackend: InsumoVariantePublicaDto[] = [];
  if (esTaza) {
    variantesBackend = insumos.filter((i) => i.categoria === 'TAZA');
  } else if (tecnica === 'NONE') {
    variantesBackend = insumos.filter(
      (i) => i.categoria === 'TEXTIL_SUBLIMACION' || i.categoria === 'TEXTIL_DTF'
    );
  } else {
    const buscada = tecnica === 'DTF' ? 'TEXTIL_DTF' : 'TEXTIL_SUBLIMACION';
    variantesBackend = insumos.filter((i) => i.categoria === buscada);
  }

  if (variantesBackend.length > 0 && esRemera) {
    const colores = Array.from(
      new Set(variantesBackend.map((v) => v.color?.trim()).filter((c): c is string => Boolean(c)))
    );
    if (colores.length > 0) return colores;
  }

  if (esRemera) {
    return tecnica === 'DTF'
      ? ['Negro', 'Blanco', 'Azul Marino']
      : ['Blanco', 'Negro', 'Gris Melange'];
  }
  if (esTaza) {
    return ['Cerámica Blanca', 'Taza Mágica', 'Asa y Fondo Color'];
  }
  return ['Blanco', 'Negro'];
}

export function formatArsMoney(amount: number | null | undefined): string {
  const numeric = Number(amount ?? 0);
  if (!Number.isFinite(numeric)) {
    return '$0';
  }
  const rounded = Math.round(numeric);
  return `$${rounded.toLocaleString('es-AR')}`;
}
