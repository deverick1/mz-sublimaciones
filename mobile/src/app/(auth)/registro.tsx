import { Link, useRouter } from 'expo-router';
import { ArrowLeft, UserPlus } from 'lucide-react-native';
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

export default function RegistroScreen() {
  const router = useRouter();
  const { palette } = useAppTheme();
  const register = useAuthStore((s) => s.register);

  const [nombre, setNombre] = useState('');
  const [apellido, setApellido] = useState('');
  const [email, setEmail] = useState('');
  const [telefono, setTelefono] = useState('');
  const [password, setPassword] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const handleRegister = async () => {
    setError(null);
    if (!nombre.trim()) {
      setError('El nombre es obligatorio.');
      return;
    }
    if (!email.trim() || !email.includes('@')) {
      setError('Ingresá un email válido.');
      return;
    }
    if (password.length < 6) {
      setError('La contraseña debe tener al menos 6 caracteres.');
      return;
    }

    setSubmitting(true);
    try {
      await register({
        nombre: nombre.trim(),
        apellido: apellido.trim(),
        email: email.trim().toLowerCase(),
        telefono: telefono.trim(),
        password,
      });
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
        setError('No se pudo completar el registro.');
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

          <View style={styles.headerBlock}>
            <Text style={[styles.title, { color: palette.text }]}>Crear cuenta</Text>
            <Text style={[styles.subtitle, { color: palette.textMuted }]}>
              Registrate gratis para guardar tus datos, seguir tus trabajos en taller y acceder a tus
              descargas.
            </Text>
          </View>

          <AppCard style={styles.formCard}>
            {error ? <ErrorBanner message={error} /> : null}

            <View style={styles.row}>
              <View style={styles.half}>
                <AppInput
                  label="Nombre *"
                  value={nombre}
                  onChangeText={setNombre}
                  placeholder="Ana"
                  autoCapitalize="words"
                />
              </View>
              <View style={styles.half}>
                <AppInput
                  label="Apellido"
                  value={apellido}
                  onChangeText={setApellido}
                  placeholder="Pérez"
                  autoCapitalize="words"
                />
              </View>
            </View>

            <AppInput
              label="Email *"
              value={email}
              onChangeText={setEmail}
              placeholder="tu@email.com"
              keyboardType="email-address"
              autoCapitalize="none"
              autoCorrect={false}
            />

            <AppInput
              label="WhatsApp / Teléfono"
              value={telefono}
              onChangeText={setTelefono}
              placeholder="3624..."
              keyboardType="phone-pad"
            />

            <AppInput
              label="Contraseña * (mínimo 6 caracteres)"
              value={password}
              onChangeText={setPassword}
              placeholder="••••••••"
              secureTextEntry
            />

            <AppButton
              label="Registrarme"
              onPress={handleRegister}
              loading={submitting}
              icon={<UserPlus size={18} color={palette.primaryContrast} />}
              style={{ marginTop: 4 }}
            />
          </AppCard>

          <View style={styles.footerRow}>
            <Text style={[styles.footerText, { color: palette.textMuted }]}>
              ¿Ya tenés cuenta?
            </Text>
            <Link href="/(auth)/login" asChild replace>
              <Pressable>
                <Text style={[styles.footerLink, { color: palette.primary }]}>Iniciar sesión</Text>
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
  headerBlock: { gap: 6 },
  title: { fontFamily: Fonts.bold, fontSize: 26, letterSpacing: -0.5 },
  subtitle: { ...Typography.bodyMd },
  formCard: { gap: SpacingScale.md },
  row: { flexDirection: 'row', gap: SpacingScale.sm },
  half: { flex: 1 },
  footerRow: {
    flexDirection: 'row',
    justifyContent: 'center',
    alignItems: 'center',
    gap: 6,
    paddingBottom: 16,
  },
  footerText: { ...Typography.bodyMd },
  footerLink: { ...Typography.labelLg },
});
