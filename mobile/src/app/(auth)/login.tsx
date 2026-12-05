import { Image } from 'expo-image';
import { Link, useRouter } from 'expo-router';
import { ArrowLeft, LogIn } from 'lucide-react-native';
import { useState } from 'react';
import {
  KeyboardAvoidingView,
  Platform,
  Pressable,
  ScrollView,
  StyleSheet,
  Text,
  View,
} from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';

import { ApiError } from '@/api/client';
import { AppButton, AppCard, AppInput, ErrorBanner } from '@/components/ui';
import { useAuthStore } from '@/stores/authStore';
import { useAppTheme } from '@/theme/ThemeProvider';
import { Fonts, Radii, SpacingScale, Typography } from '@/theme/tokens';

export default function LoginScreen() {
  const router = useRouter();
  const { palette } = useAppTheme();
  const login = useAuthStore((s) => s.login);

  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const handleLogin = async () => {
    setError(null);
    const trimmedEmail = email.trim();
    if (!trimmedEmail || !trimmedEmail.includes('@')) {
      setError('Ingresá un email válido.');
      return;
    }
    if (!password) {
      setError('Ingresá tu contraseña.');
      return;
    }

    setSubmitting(true);
    try {
      await login(trimmedEmail, password);
      if (router.canGoBack()) {
        router.back();
      } else {
        router.replace('/');
      }
    } catch (err) {
      if (err instanceof ApiError) {
        setError(err.message);
      } else if (err instanceof Error) {
        setError(err.message);
      } else {
        setError('No se pudo iniciar sesión. Revisá tus credenciales.');
      }
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <SafeAreaView style={[styles.safe, { backgroundColor: palette.bg }]}>
      <KeyboardAvoidingView
        style={styles.flex}
        behavior={Platform.OS === 'ios' ? 'padding' : undefined}>
        <ScrollView contentContainerStyle={styles.content} keyboardShouldPersistTaps="handled">
          <Pressable
            onPress={() => (router.canGoBack() ? router.back() : router.replace('/'))}
            style={[styles.backBtn, { backgroundColor: palette.surface2, borderColor: palette.border }]}>
            <ArrowLeft size={18} color={palette.text} />
            <Text style={[styles.backText, { color: palette.text }]}>Volver</Text>
          </Pressable>

          <View style={styles.brandBlock}>
            <Image
              source={require('@/assets/mz/logo-mz.jpg')}
              style={[styles.logo, { borderColor: palette.border }]}
              contentFit="cover"
            />
            <Text style={[styles.title, { color: palette.text }]}>Iniciar sesión</Text>
            <Text style={[styles.subtitle, { color: palette.textMuted }]}>
              Ingresá para seguir tus pedidos, pagar con Mercado Pago y descargar packs digitales.
            </Text>
          </View>

          <AppCard style={styles.formCard}>
            {error ? <ErrorBanner message={error} /> : null}

            <AppInput
              label="Email"
              value={email}
              onChangeText={setEmail}
              placeholder="tu@email.com"
              keyboardType="email-address"
              autoCapitalize="none"
              autoCorrect={false}
              textContentType="emailAddress"
            />

            <AppInput
              label="Contraseña"
              value={password}
              onChangeText={setPassword}
              placeholder="••••••••"
              secureTextEntry
              textContentType="password"
              onSubmitEditing={handleLogin}
            />

            <AppButton
              label="Ingresar"
              onPress={handleLogin}
              loading={submitting}
              icon={<LogIn size={18} color={palette.primaryContrast} />}
              style={{ marginTop: 4 }}
            />
          </AppCard>

          <View style={styles.footerRow}>
            <Text style={[styles.footerText, { color: palette.textMuted }]}>
              ¿Todavía no tenés cuenta?
            </Text>
            <Link href="/(auth)/registro" asChild replace>
              <Pressable>
                <Text style={[styles.footerLink, { color: palette.primary }]}>Crear cuenta</Text>
              </Pressable>
            </Link>
          </View>
        </ScrollView>
      </KeyboardAvoidingView>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safe: { flex: 1 },
  flex: { flex: 1 },
  content: {
    padding: SpacingScale.lg,
    gap: SpacingScale.lg,
    flexGrow: 1,
    justifyContent: 'center',
  },
  backBtn: {
    alignSelf: 'flex-start',
    flexDirection: 'row',
    alignItems: 'center',
    gap: 6,
    paddingHorizontal: 12,
    paddingVertical: 8,
    borderRadius: Radii.pill,
    borderWidth: 1,
  },
  backText: { fontFamily: Fonts.semiBold, fontSize: 13 },
  brandBlock: {
    alignItems: 'center',
    gap: 8,
  },
  logo: {
    width: 68,
    height: 68,
    borderRadius: Radii.card,
    borderWidth: 1,
  },
  title: {
    fontFamily: Fonts.bold,
    fontSize: 26,
    letterSpacing: -0.5,
  },
  subtitle: {
    ...Typography.bodyMd,
    textAlign: 'center',
    maxWidth: 320,
  },
  formCard: {
    gap: SpacingScale.md,
  },
  footerRow: {
    flexDirection: 'row',
    justifyContent: 'center',
    alignItems: 'center',
    gap: 6,
  },
  footerText: { ...Typography.bodyMd },
  footerLink: { ...Typography.labelLg },
});
