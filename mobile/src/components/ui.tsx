import type { ReactNode } from 'react';
import {
  ActivityIndicator,
  Pressable,
  StyleSheet,
  Text,
  TextInput,
  View,
  type StyleProp,
  type TextInputProps,
  type ViewStyle,
} from 'react-native';

import { useAppTheme } from '@/theme/ThemeProvider';
import { Fonts, Radii, SpacingScale, Typography } from '@/theme/tokens';

type ButtonVariant = 'primary' | 'secondary' | 'accent' | 'success' | 'ghost' | 'danger';

interface AppButtonProps {
  label: string;
  onPress: () => void;
  variant?: ButtonVariant;
  loading?: boolean;
  disabled?: boolean;
  icon?: ReactNode;
  iconRight?: ReactNode;
  style?: StyleProp<ViewStyle>;
}

export function AppButton({
  label,
  onPress,
  variant = 'primary',
  loading = false,
  disabled = false,
  icon,
  iconRight,
  style,
}: AppButtonProps) {
  const { palette } = useAppTheme();

  const colorsByVariant: Record<
    ButtonVariant,
    { bg: string; text: string; border: string }
  > = {
    primary: { bg: palette.primary, text: palette.primaryContrast, border: palette.primary },
    accent: { bg: palette.accent, text: palette.accentContrast, border: palette.accent },
    success: { bg: palette.success, text: palette.onSuccess, border: palette.success },
    secondary: { bg: palette.surface2, text: palette.text, border: palette.border },
    ghost: { bg: 'transparent', text: palette.primary, border: 'transparent' },
    danger: { bg: palette.dangerSoft, text: palette.onDangerSoft, border: palette.danger },
  };

  const colors = colorsByVariant[variant];
  const isDisabled = disabled || loading;

  return (
    <Pressable
      onPress={onPress}
      disabled={isDisabled}
      accessibilityRole="button"
      style={({ pressed }) => [
        styles.button,
        {
          backgroundColor: colors.bg,
          borderColor: colors.border,
          opacity: isDisabled ? 0.55 : pressed ? 0.88 : 1,
        },
        style,
      ]}>
      {loading ? (
        <ActivityIndicator size="small" color={colors.text} />
      ) : (
        <>
          {icon}
          <Text style={[styles.buttonText, { color: colors.text }]}>{label}</Text>
          {iconRight}
        </>
      )}
    </Pressable>
  );
}

export function AppCard({
  children,
  style,
}: {
  children: ReactNode;
  style?: StyleProp<ViewStyle>;
}) {
  const { palette } = useAppTheme();
  return (
    <View
      style={[
        styles.card,
        { backgroundColor: palette.surface, borderColor: palette.border },
        style,
      ]}>
      {children}
    </View>
  );
}

type BadgeTone = 'primary' | 'accent' | 'success' | 'warning' | 'danger' | 'neutral';

export function AppBadge({ label, tone = 'primary' }: { label: string; tone?: BadgeTone }) {
  const { palette } = useAppTheme();
  const tones: Record<BadgeTone, { bg: string; text: string }> = {
    primary: { bg: palette.primarySoft, text: palette.onPrimarySoft },
    accent: { bg: palette.accentSoft, text: palette.accent },
    success: { bg: palette.successSoft, text: palette.onSuccessSoft },
    warning: { bg: palette.warningSoft, text: palette.onWarningSoft },
    danger: { bg: palette.dangerSoft, text: palette.onDangerSoft },
    neutral: { bg: palette.surface2, text: palette.textMuted },
  };
  const { bg, text } = tones[tone];

  return (
    <View style={[styles.badge, { backgroundColor: bg }]}>
      <Text style={[styles.badgeText, { color: text }]} numberOfLines={1}>
        {label}
      </Text>
    </View>
  );
}

interface AppInputProps extends TextInputProps {
  label: string;
  error?: string | null;
}

export function AppInput({ label, error, style, ...rest }: AppInputProps) {
  const { palette } = useAppTheme();
  return (
    <View style={styles.inputGroup}>
      <Text style={[styles.inputLabel, { color: palette.text }]}>{label}</Text>
      <TextInput
        placeholderTextColor={palette.textMuted}
        style={[
          styles.input,
          {
            backgroundColor: palette.surface,
            borderColor: error ? palette.danger : palette.border,
            color: palette.text,
          },
          style,
        ]}
        {...rest}
      />
      {error ? <Text style={[styles.inputError, { color: palette.danger }]}>{error}</Text> : null}
    </View>
  );
}

export function ErrorBanner({
  message,
  onRetry,
}: {
  message: string;
  onRetry?: () => void;
}) {
  const { palette } = useAppTheme();
  return (
    <View
      style={[
        styles.banner,
        { backgroundColor: palette.dangerSoft, borderColor: palette.danger },
      ]}>
      <Text style={[styles.bannerText, { color: palette.onDangerSoft }]}>{message}</Text>
      {onRetry ? (
        <Pressable onPress={onRetry} style={styles.bannerRetry}>
          <Text style={[styles.bannerRetryText, { color: palette.onDangerSoft }]}>Reintentar</Text>
        </Pressable>
      ) : null}
    </View>
  );
}

export function EmptyState({
  icon,
  title,
  description,
  actionLabel,
  onAction,
}: {
  icon?: ReactNode;
  title: string;
  description: string;
  actionLabel?: string;
  onAction?: () => void;
}) {
  const { palette } = useAppTheme();
  return (
    <View style={styles.emptyWrap}>
      {icon ? (
        <View style={[styles.emptyIcon, { backgroundColor: palette.surface2 }]}>{icon}</View>
      ) : null}
      <Text style={[styles.emptyTitle, { color: palette.text }]}>{title}</Text>
      <Text style={[styles.emptyDesc, { color: palette.textMuted }]}>{description}</Text>
      {actionLabel && onAction ? (
        <AppButton label={actionLabel} onPress={onAction} style={{ marginTop: 8 }} />
      ) : null}
    </View>
  );
}

export function LoadingState({ label = 'Cargando...' }: { label?: string }) {
  const { palette } = useAppTheme();
  return (
    <View style={styles.loadingWrap}>
      <ActivityIndicator size="large" color={palette.primary} />
      <Text style={[styles.loadingLabel, { color: palette.textMuted }]}>{label}</Text>
    </View>
  );
}

const styles = StyleSheet.create({
  button: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    gap: SpacingScale.sm,
    minHeight: 48,
    paddingHorizontal: SpacingScale.lg,
    borderRadius: Radii.md,
    borderWidth: 1,
  },
  buttonText: {
    ...Typography.labelLg,
  },
  card: {
    borderRadius: Radii.card,
    borderWidth: 1,
    padding: SpacingScale.lg,
  },
  badge: {
    alignSelf: 'flex-start',
    paddingHorizontal: 10,
    paddingVertical: 4,
    borderRadius: Radii.pill,
  },
  badgeText: {
    ...Typography.labelSm,
  },
  inputGroup: {
    gap: 6,
  },
  inputLabel: {
    ...Typography.labelMd,
  },
  input: {
    minHeight: 48,
    borderRadius: Radii.md,
    borderWidth: 1,
    paddingHorizontal: 14,
    ...Typography.bodyMd,
  },
  inputError: {
    ...Typography.bodySm,
    fontFamily: Fonts.bodyMedium,
  },
  banner: {
    borderRadius: Radii.md,
    borderWidth: 1,
    padding: 12,
    gap: 8,
  },
  bannerText: {
    ...Typography.bodyMd,
    fontFamily: Fonts.bodySemiBold,
  },
  bannerRetry: {
    alignSelf: 'flex-start',
    paddingVertical: 4,
  },
  bannerRetryText: {
    ...Typography.labelMd,
    textDecorationLine: 'underline',
  },
  emptyWrap: {
    alignItems: 'center',
    justifyContent: 'center',
    padding: SpacingScale.xl,
    gap: 8,
  },
  emptyIcon: {
    width: 56,
    height: 56,
    borderRadius: 28,
    alignItems: 'center',
    justifyContent: 'center',
    marginBottom: 4,
  },
  emptyTitle: {
    ...Typography.headlineMd,
    textAlign: 'center',
  },
  emptyDesc: {
    ...Typography.bodyMd,
    textAlign: 'center',
  },
  loadingWrap: {
    flex: 1,
    minHeight: 220,
    alignItems: 'center',
    justifyContent: 'center',
    gap: 12,
  },
  loadingLabel: {
    ...Typography.bodyMd,
  },
});
