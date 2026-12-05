/**
 * MZ Sublimaciones — Sistema de Diseño Unificado (Claro / Oscuro)
 * Alineado con los tokens de diseño móvil (Space Grotesk + Inter) y paridad Light/Dark.
 */

export interface ThemePalette {
  bg: string;
  surface: string;
  surface2: string;
  surface3: string;
  border: string;
  borderStrong: string;
  text: string;
  textMuted: string;
  primary: string;
  primaryHover: string;
  primarySoft: string;
  onPrimarySoft: string;
  primaryContrast: string;
  accent: string;
  accentHover: string;
  accentSoft: string;
  accentContrast: string;
  success: string;
  onSuccess: string;
  successSoft: string;
  onSuccessSoft: string;
  warning: string;
  warningSoft: string;
  onWarningSoft: string;
  danger: string;
  onDanger: string;
  dangerSoft: string;
  onDangerSoft: string;
  info: string;
  infoSoft: string;
  overlay: string;
}

export const LightPalette: ThemePalette = {
  bg: '#FAFAFC',
  surface: '#FFFFFF',
  surface2: '#F3F4F8',
  surface3: '#E8EBF2',
  border: '#E2E6EF',
  borderStrong: '#B8C2D6',
  text: '#0F172A',
  textMuted: '#475569',
  primary: '#4F46E5',
  primaryHover: '#4338CA',
  primarySoft: '#EEF2FF',
  onPrimarySoft: '#3730A3',
  primaryContrast: '#FFFFFF',
  accent: '#D9480F',
  accentHover: '#B83A0B',
  accentSoft: '#FFF1EB',
  accentContrast: '#FFFFFF',
  success: '#0D6E4E',
  onSuccess: '#FFFFFF',
  successSoft: '#E6F6EF',
  onSuccessSoft: '#065F46',
  warning: '#9A5508',
  warningSoft: '#FEF3C7',
  onWarningSoft: '#78350F',
  danger: '#B4232C',
  onDanger: '#FFFFFF',
  dangerSoft: '#FDECEC',
  onDangerSoft: '#991B1B',
  info: '#1D4ED8',
  infoSoft: '#EBF3FE',
  overlay: 'rgba(15, 23, 42, 0.56)',
};

export const DarkPalette: ThemePalette = {
  bg: '#09090B',
  surface: '#111318',
  surface2: '#181B23',
  surface3: '#222633',
  border: '#262B38',
  borderStrong: '#3E475C',
  text: '#F8FAFC',
  textMuted: '#94A3B8',
  primary: '#818CF8',
  primaryHover: '#A5B4FC',
  primarySoft: '#1E1B4B',
  onPrimarySoft: '#E0E7FF',
  primaryContrast: '#0F172A',
  accent: '#FB923C',
  accentHover: '#FDBA74',
  accentSoft: 'rgba(251, 146, 60, 0.16)',
  accentContrast: '#1C0D04',
  success: '#34D399',
  onSuccess: '#064E3B',
  successSoft: '#064E3B',
  onSuccessSoft: '#A7F3D0',
  warning: '#FBBF24',
  warningSoft: '#451A03',
  onWarningSoft: '#FEF3C7',
  danger: '#F87171',
  onDanger: '#450A0A',
  dangerSoft: '#450A0A',
  onDangerSoft: '#FEE2E2',
  info: '#7CB3FF',
  infoSoft: 'rgba(124, 179, 255, 0.16)',
  overlay: 'rgba(5, 7, 12, 0.78)',
};

export const Fonts = {
  regular: 'Inter_400Regular',
  medium: 'Inter_500Medium',
  semiBold: 'Inter_600SemiBold',
  bold: 'Inter_700Bold',
  extraBold: 'Inter_800ExtraBold',
  headlineSemiBold: 'Inter_600SemiBold',
  headlineBold: 'Inter_700Bold',
  bodyRegular: 'Inter_400Regular',
  bodyMedium: 'Inter_500Medium',
  bodySemiBold: 'Inter_600SemiBold',
  bodyBold: 'Inter_700Bold',
} as const;

export const Typography = {
  displayMobile: {
    fontFamily: Fonts.extraBold,
    fontSize: 28,
    lineHeight: 34,
    letterSpacing: -0.6,
  },
  headlineLg: {
    fontFamily: Fonts.bold,
    fontSize: 22,
    lineHeight: 28,
    letterSpacing: -0.4,
  },
  headlineMd: {
    fontFamily: Fonts.bold,
    fontSize: 18,
    lineHeight: 24,
    letterSpacing: -0.3,
  },
  headlineSm: {
    fontFamily: Fonts.bold,
    fontSize: 16,
    lineHeight: 22,
    letterSpacing: -0.2,
  },
  titleLg: {
    fontFamily: Fonts.bodySemiBold,
    fontSize: 16,
    lineHeight: 22,
    letterSpacing: 0,
  },
  titleMd: {
    fontFamily: Fonts.bodySemiBold,
    fontSize: 14,
    lineHeight: 20,
    letterSpacing: 0,
  },
  bodyLg: {
    fontFamily: Fonts.bodyRegular,
    fontSize: 16,
    lineHeight: 24,
    letterSpacing: 0,
  },
  bodyMd: {
    fontFamily: Fonts.bodyRegular,
    fontSize: 14,
    lineHeight: 20,
    letterSpacing: 0,
  },
  bodySm: {
    fontFamily: Fonts.bodyRegular,
    fontSize: 12,
    lineHeight: 16,
    letterSpacing: 0,
  },
  labelLg: {
    fontFamily: Fonts.bodySemiBold,
    fontSize: 14,
    lineHeight: 20,
    letterSpacing: 0.1,
  },
  labelMd: {
    fontFamily: Fonts.bodySemiBold,
    fontSize: 12,
    lineHeight: 16,
    letterSpacing: 0.2,
  },
  labelSm: {
    fontFamily: Fonts.bodySemiBold,
    fontSize: 11,
    lineHeight: 14,
    letterSpacing: 0.3,
  },
  tabular: {
    fontVariant: ['tabular-nums'] as ('tabular-nums')[],
  },
} as const;

export const Radii = {
  sm: 8,
  md: 12,
  card: 16,
  xl: 20,
  pill: 999,
} as const;

export const SpacingScale = {
  xs: 4,
  sm: 8,
  md: 12,
  lg: 16,
  xl: 24,
  xxl: 32,
} as const;

export function getPalette(scheme: 'light' | 'dark' | null | undefined): ThemePalette {
  return scheme === 'dark' ? DarkPalette : LightPalette;
}

/**
 * Convierte nombres comerciales de color (ej. "Blanco", "Gris Melange", "Azul Marino")
 * a un hex visualmente representativo para swatches circulares.
 */
export function resolveColorSwatchHex(colorName: string): string {
  const c = colorName
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .toLowerCase();

  if (c.includes('blanco') || c.includes('blanca') || c.includes('crudo')) return '#FFFFFF';
  if (c.includes('negro') || c.includes('negra') || c.includes('magica')) return '#0F172A';
  if (c.includes('gris') || c.includes('melange') || c.includes('plata')) return '#CBD5E1';
  if (c.includes('marino') || c.includes('navy')) return '#1E3A8A';
  if (c.includes('azul') || c.includes('francia')) return '#2563EB';
  if (c.includes('celeste') || c.includes('turquesa')) return '#38BDF8';
  if (c.includes('rojo') || c.includes('bordo') || c.includes('granate')) return '#DC2626';
  if (c.includes('rosa') || c.includes('fucsia')) return '#EC4899';
  if (c.includes('verde') || c.includes('oliva')) return '#15803D';
  if (c.includes('amarillo') || c.includes('oro') || c.includes('mostaza')) return '#EAB308';
  if (c.includes('naranja')) return '#EA580C';
  if (c.includes('violeta') || c.includes('lila') || c.includes('morado')) return '#7C3AED';
  if (c.includes('beige') || c.includes('arena') || c.includes('crema')) return '#E7DFC6';
  if (c.includes('marron') || c.includes('cafe')) return '#78350F';
  if (c.includes('color')) return '#4F46E5';
  return '#E2E8F0';
}
