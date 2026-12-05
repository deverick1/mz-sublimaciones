import { KeyRound, LogOut, Moon, Save, ShieldAlert, Sun } from 'lucide-react-native';
import { useEffect, useState } from 'react';
import { Alert, Pressable, StyleSheet, Text, View } from 'react-native';

import { ApiError } from '@/api/client';
import {
  actualizarClienteDatosApi,
  cambiarPasswordApi,
  eliminarCuentaApi,
} from '@/api/endpoints';
import type { ClienteDatosDto } from '@/api/types';
import { AppButton, AppCard, AppInput, ErrorBanner } from '@/components/ui';
import { useAppTheme, type ThemePreference } from '@/theme/ThemeProvider';
import { Fonts, Radii, SpacingScale, Typography } from '@/theme/tokens';

const THEME_OPTIONS: { key: ThemePreference; label: string }[] = [
  { key: 'system', label: 'Sistema' },
  { key: 'light', label: 'Claro' },
  { key: 'dark', label: 'Oscuro' },
];

export function DatosSection({
  datos,
  onSaved,
}: {
  datos: ClienteDatosDto | undefined;
  onSaved: () => void;
}) {
  const { palette } = useAppTheme();
  const [nombre, setNombre] = useState(datos?.nombre ?? '');
  const [apellido, setApellido] = useState(datos?.apellido ?? '');
  const [telefono, setTelefono] = useState(datos?.telefono ?? '');
  const [direccion, setDireccion] = useState(datos?.direccion ?? '');
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [successMsg, setSuccessMsg] = useState<string | null>(null);

  useEffect(() => {
    if (datos) {
      setNombre(datos.nombre ?? '');
      setApellido(datos.apellido ?? '');
      setTelefono(datos.telefono ?? '');
      setDireccion(datos.direccion ?? '');
    }
  }, [datos]);

  const handleSave = async () => {
    setError(null);
    setSuccessMsg(null);
    if (!nombre.trim()) {
      setError('El nombre no puede quedar vacío.');
      return;
    }

    setSaving(true);
    try {
      await actualizarClienteDatosApi({
        nombre: nombre.trim(),
        apellido: apellido.trim(),
        telefono: telefono.trim(),
        direccion: direccion.trim(),
      });
      setSuccessMsg('Datos actualizados correctamente.');
      onSaved();
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'No se pudieron actualizar tus datos.');
    } finally {
      setSaving(false);
    }
  };

  return (
    <AppCard style={styles.card}>
      <Text style={[styles.sectionTitle, { color: palette.text }]}>Mis datos personales</Text>
      {error ? <ErrorBanner message={error} /> : null}
      {successMsg ? (
        <View style={[styles.okBox, { backgroundColor: palette.successSoft }]}>
          <Text style={[styles.okText, { color: palette.success }]}>{successMsg}</Text>
        </View>
      ) : null}

      <AppInput label="Nombre" value={nombre} onChangeText={setNombre} autoCapitalize="words" />
      <AppInput
        label="Apellido"
        value={apellido}
        onChangeText={setApellido}
        autoCapitalize="words"
      />
      <AppInput
        label="Teléfono / WhatsApp"
        value={telefono}
        onChangeText={setTelefono}
        keyboardType="phone-pad"
      />
      <AppInput
        label="Dirección de envío habitual"
        value={direccion}
        onChangeText={setDireccion}
        placeholder="Calle, número, localidad..."
      />

      <AppButton
        label="Guardar cambios"
        loading={saving}
        icon={<Save size={16} color={palette.primaryContrast} />}
        onPress={() => void handleSave()}
      />
    </AppCard>
  );
}

export function SeguridadSection({
  isAuthenticated = true,
  isCliente,
  onLogout,
  onAccountDeleted,
}: {
  isAuthenticated?: boolean;
  isCliente: boolean;
  onLogout: () => void;
  onAccountDeleted: () => void;
}) {
  const { palette, preference, setPreference } = useAppTheme();
  const [actual, setActual] = useState('');
  const [nueva, setNueva] = useState('');
  const [confirmar, setConfirmar] = useState('');
  const [savingPass, setSavingPass] = useState(false);
  const [deleting, setDeleting] = useState(false);
  const [passError, setPassError] = useState<string | null>(null);
  const [passOk, setPassOk] = useState<string | null>(null);

  const handleChangePassword = async () => {
    setPassError(null);
    setPassOk(null);
    if (!actual || !nueva || !confirmar) {
      setPassError('Completá todos los campos.');
      return;
    }
    if (nueva.length < 6) {
      setPassError('La nueva contraseña debe tener al menos 6 caracteres.');
      return;
    }
    if (nueva !== confirmar) {
      setPassError('La confirmación no coincide con la nueva contraseña.');
      return;
    }
    if (actual === nueva) {
      setPassError('La nueva contraseña debe ser diferente a la actual.');
      return;
    }

    setSavingPass(true);
    try {
      const res = await cambiarPasswordApi({ actual, nueva });
      setActual('');
      setNueva('');
      setConfirmar('');
      setPassOk(res.mensaje || 'Contraseña actualizada correctamente.');
    } catch (err) {
      setPassError(err instanceof ApiError ? err.message : 'No se pudo cambiar la contraseña.');
    } finally {
      setSavingPass(false);
    }
  };

  const handleDeleteAccountPrompt = () => {
    Alert.alert(
      '¿Eliminar tu cuenta?',
      'Esta acción elimina tu usuario y datos de cliente. Tus pedidos históricos se conservan desvinculados. No se puede deshacer.',
      [
        { text: 'Cancelar', style: 'cancel' },
        {
          text: 'Sí, eliminar cuenta',
          style: 'destructive',
          onPress: () => {
            setDeleting(true);
            eliminarCuentaApi()
              .then(() => {
                onAccountDeleted();
              })
              .catch((err) => {
                Alert.alert(
                  'Error',
                  err instanceof ApiError ? err.message : 'No se pudo eliminar la cuenta.'
                );
              })
              .finally(() => setDeleting(false));
          },
        },
      ]
    );
  };

  return (
    <View style={styles.wrap}>
      <AppCard style={styles.card}>
        <Text style={[styles.sectionTitle, { color: palette.text }]}>Apariencia</Text>
        <View style={styles.themeRow}>
          {THEME_OPTIONS.map((opt) => {
            const active = preference === opt.key;
            return (
              <Pressable
                key={opt.key}
                onPress={() => setPreference(opt.key)}
                style={[
                  styles.themeChip,
                  {
                    backgroundColor: active ? palette.primarySoft : palette.surface2,
                    borderColor: active ? palette.primary : palette.border,
                  },
                ]}>
                {opt.key === 'light' ? (
                  <Sun size={14} color={active ? palette.primary : palette.textMuted} />
                ) : opt.key === 'dark' ? (
                  <Moon size={14} color={active ? palette.primary : palette.textMuted} />
                ) : null}
                <Text
                  style={[
                    styles.themeChipText,
                    { color: active ? palette.primary : palette.textMuted },
                  ]}>
                  {opt.label}
                </Text>
              </Pressable>
            );
          })}
        </View>
      </AppCard>

      {isCliente ? (
        <AppCard style={styles.card}>
          <View style={styles.headRow}>
            <KeyRound size={17} color={palette.primary} />
            <Text style={[styles.sectionTitle, { color: palette.text }]}>Cambiar contraseña</Text>
          </View>
          {passError ? <ErrorBanner message={passError} /> : null}
          {passOk ? (
            <View style={[styles.okBox, { backgroundColor: palette.successSoft }]}>
              <Text style={[styles.okText, { color: palette.success }]}>{passOk}</Text>
            </View>
          ) : null}
          <AppInput
            label="Contraseña actual"
            value={actual}
            onChangeText={setActual}
            secureTextEntry
            placeholder="••••••••"
          />
          <AppInput
            label="Nueva contraseña (mín. 6 caracteres)"
            value={nueva}
            onChangeText={setNueva}
            secureTextEntry
            placeholder="••••••••"
          />
          <AppInput
            label="Repetir nueva contraseña"
            value={confirmar}
            onChangeText={setConfirmar}
            secureTextEntry
            placeholder="••••••••"
          />
          <AppButton
            label="Actualizar contraseña"
            loading={savingPass}
            onPress={() => void handleChangePassword()}
          />
        </AppCard>
      ) : null}

      {isAuthenticated ? (
        <AppButton
          label="Cerrar sesión"
          variant="secondary"
          icon={<LogOut size={17} color={palette.text} />}
          onPress={onLogout}
        />
      ) : null}

      {isCliente ? (
        <AppCard style={[styles.card, { borderColor: palette.danger }]}>
          <View style={styles.headRow}>
            <ShieldAlert size={17} color={palette.danger} />
            <Text style={[styles.sectionTitle, { color: palette.danger }]}>Zona de peligro</Text>
          </View>
          <Text style={[styles.dangerHint, { color: palette.textMuted }]}>
            Podés dar de baja tu cuenta de cliente en cualquier momento.
          </Text>
          <AppButton
            label="Eliminar mi cuenta"
            variant="danger"
            loading={deleting}
            onPress={handleDeleteAccountPrompt}
          />
        </AppCard>
      ) : null}
    </View>
  );
}

const styles = StyleSheet.create({
  wrap: { gap: SpacingScale.md },
  card: { gap: SpacingScale.md },
  headRow: { flexDirection: 'row', alignItems: 'center', gap: 8 },
  sectionTitle: { ...Typography.headlineSm },
  okBox: { padding: 10, borderRadius: Radii.md },
  okText: { fontFamily: Fonts.semiBold, fontSize: 13 },
  themeRow: { flexDirection: 'row', gap: SpacingScale.sm },
  themeChip: {
    flex: 1,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    gap: 6,
    paddingVertical: 10,
    borderRadius: Radii.md,
    borderWidth: 1,
  },
  themeChipText: { fontFamily: Fonts.semiBold, fontSize: 13 },
  dangerHint: { fontFamily: Fonts.regular, fontSize: 13, lineHeight: 18 },
});
