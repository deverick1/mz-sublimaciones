import { useQuery, useQueryClient } from '@tanstack/react-query';
import * as Clipboard from 'expo-clipboard';
import * as Linking from 'expo-linking';
import { useRouter } from 'expo-router';
import * as WebBrowser from 'expo-web-browser';
import {
  ArrowLeft,
  Building2,
  Check,
  CheckCircle2,
  Copy,
  CreditCard,
  LogIn,
  MessageCircle,
  Truck,
} from 'lucide-react-native';
import { useEffect, useMemo, useState } from 'react';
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
import {
  cotizarCarritoApi,
  fetchConfiguracionPagoPublica,
  iniciarCheckoutMercadoPagoApi,
  registrarPedidoTransferenciaApi,
} from '@/api/endpoints';
import type { CheckoutPagoResponse, FormaEntrega } from '@/api/types';
import { AppBadge, AppButton, AppCard, AppInput, ErrorBanner } from '@/components/ui';
import { formatArsMoney } from '@/features/catalogo/catalogLogic';
import {
  buildCheckoutProPayload,
  buildCotizacionRequest,
  buildTransferenciaPayload,
  buildWhatsAppComprobanteUrl,
  isSoloDigitalCart,
  parsePagoRetornoUrl,
} from '@/features/checkout/checkoutPayload';
import { useAuthStore } from '@/stores/authStore';
import { useCartStore } from '@/stores/cartStore';
import { useAppTheme } from '@/theme/ThemeProvider';
import { Fonts, Radii, SpacingScale, Typography } from '@/theme/tokens';

type MetodoPago = 'mercadopago' | 'transferencia';
type TipoCobroChoice = 'SENA_50' | 'TOTAL_100';

export default function CheckoutScreen() {
  const router = useRouter();
  const queryClient = useQueryClient();
  const { palette } = useAppTheme();

  const items = useCartStore((s) => s.items);
  const clearCart = useCartStore((s) => s.clearCart);
  const user = useAuthStore((s) => s.user);
  const token = useAuthStore((s) => s.token);

  const soloDigital = useMemo(() => isSoloDigitalCart(items), [items]);
  const cotizacionReq = useMemo(() => buildCotizacionRequest(items), [items]);

  const quoteQuery = useQuery({
    queryKey: ['checkout-cotizacion', JSON.stringify(cotizacionReq)],
    queryFn: () => cotizarCarritoApi(cotizacionReq!),
    enabled: Boolean(cotizacionReq),
  });

  const configPagoQuery = useQuery({
    queryKey: ['config-pago-publica'],
    queryFn: fetchConfiguracionPagoPublica,
  });

  const [formaEntrega, setFormaEntrega] = useState<FormaEntrega>(
    soloDigital ? 'DIGITAL' : 'RETIRO'
  );
  const [direccionEntrega, setDireccionEntrega] = useState('');
  const [notas, setNotas] = useState('');
  const [metodoPago, setMetodoPago] = useState<MetodoPago>('mercadopago');
  const [tipoPagoMp, setTipoPagoMp] = useState<TipoCobroChoice>(
    soloDigital ? 'TOTAL_100' : 'SENA_50'
  );

  const [nombreContacto, setNombreContacto] = useState(user?.nombre ?? '');
  const [telefonoContacto, setTelefonoContacto] = useState('');
  const [copiedField, setCopiedField] = useState<'alias' | 'cbu' | null>(null);

  const [submitting, setSubmitting] = useState(false);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [transferSuccess, setTransferSuccess] = useState<CheckoutPagoResponse | null>(null);

  useEffect(() => {
    if (soloDigital) {
      setFormaEntrega('DIGITAL');
      setTipoPagoMp('TOTAL_100');
    } else if (formaEntrega === 'DIGITAL') {
      setFormaEntrega('RETIRO');
    }
  }, [soloDigital, formaEntrega]);

  useEffect(() => {
    if (user?.nombre && !nombreContacto) {
      setNombreContacto(user.nombre);
    }
  }, [user?.nombre, nombreContacto]);

  const fallbackTotal = items.reduce((sum, i) => sum + i.precio * i.cantidad, 0);
  const total = quoteQuery.data ? Number(quoteQuery.data.total) : fallbackTotal;
  const montoSena50 = quoteQuery.data
    ? Number(quoteQuery.data.montoSena50)
    : Math.round(total * 50) / 100;

  const bankConfig = configPagoQuery.data ?? {
    titular: 'MZ Sublimaciones (Alexis Marangoni)',
    alias: 'MZ.SUBLIMACIONES.MP',
    cbu: '0000003100010002000300',
    banco: 'Mercado Pago / Banco del Chaco',
    whatsappComprobante: '5493624941616',
    instruccionesExtra:
      'Al confirmar te damos el enlace directo para enviar el comprobante por WhatsApp.',
  };

  const handleCopy = async (field: 'alias' | 'cbu', value: string) => {
    await Clipboard.setStringAsync(value);
    setCopiedField(field);
    setTimeout(() => setCopiedField(null), 2000);
  };

  const handleConfirmOrder = async () => {
    setErrorMsg(null);
    if (items.length === 0) {
      setErrorMsg('Tu carrito está vacío.');
      return;
    }
    if (formaEntrega === 'ENVIO' && !direccionEntrega.trim()) {
      setErrorMsg('Ingresá la dirección de envío.');
      return;
    }

    if (metodoPago === 'mercadopago') {
      if (!token || !user) {
        setErrorMsg('Iniciá sesión con tu cuenta antes de finalizar el pago con Mercado Pago.');
        return;
      }

      setSubmitting(true);
      try {
        const mobileReturnUrl = Linking.createURL('pago-retorno');
        const payload = buildCheckoutProPayload({
          items,
          tipoPago: tipoPagoMp,
          formaEntrega,
          direccionEntrega,
          notas,
          mobileReturnUrl,
        });

        const response = await iniciarCheckoutMercadoPagoApi(payload);
        if (!response.initPoint || !/^https?:\/\//i.test(response.initPoint)) {
          throw new Error('No se recibió un enlace válido de Mercado Pago Checkout Pro.');
        }

        const browserResult = await WebBrowser.openAuthSessionAsync(
          response.initPoint,
          mobileReturnUrl
        );

        if (browserResult.type === 'success' && browserResult.url) {
          const parsed = parsePagoRetornoUrl(browserResult.url);
          if (parsed.pago !== 'rechazado') {
            clearCart();
            void queryClient.invalidateQueries({ queryKey: ['cliente-pedidos'] });
            void queryClient.invalidateQueries({ queryKey: ['cliente-descargas'] });
          }
          router.replace({
            pathname: '/pago-retorno',
            params: {
              pago: parsed.pago,
              pedidoId: String(parsed.pedidoId ?? response.pedidoId),
              codigo: response.codigo,
            },
          });
          return;
        }

        // Usuario cerró el navegador manualmente antes del redirect automático
        router.replace({
          pathname: '/pago-retorno',
          params: {
            pago: 'pendiente',
            pedidoId: String(response.pedidoId),
            codigo: response.codigo,
          },
        });
      } catch (err) {
        if (err instanceof ApiError) {
          setErrorMsg(err.message);
        } else if (err instanceof Error) {
          setErrorMsg(err.message);
        } else {
          setErrorMsg('No se pudo iniciar Checkout Pro de Mercado Pago.');
        }
      } finally {
        setSubmitting(false);
      }
      return;
    }

    // Transferencia Bancaria
    if (!nombreContacto.trim()) {
      setErrorMsg('Ingresá tu nombre y apellido.');
      return;
    }
    if (!telefonoContacto.trim()) {
      setErrorMsg('Ingresá tu número de WhatsApp para coordinar el comprobante.');
      return;
    }

    setSubmitting(true);
    try {
      const payload = buildTransferenciaPayload({
        items,
        nombre: nombreContacto,
        telefono: telefonoContacto,
        email: user?.email ?? '',
        formaEntrega,
        direccionEntrega,
        notas,
        tipoCobro: 'total',
      });
      const res = await registrarPedidoTransferenciaApi(payload);
      clearCart();
      setTransferSuccess(res);
    } catch (err) {
      if (err instanceof ApiError) {
        setErrorMsg(err.message);
      } else if (err instanceof Error) {
        setErrorMsg(err.message);
      } else {
        setErrorMsg('No se pudo registrar el pedido por transferencia.');
      }
    } finally {
      setSubmitting(false);
    }
  };

  if (transferSuccess) {
    const waUrl = buildWhatsAppComprobanteUrl(
      bankConfig.whatsappComprobante,
      transferSuccess.pedidoId
    );
    return (
      <SafeAreaView style={[styles.safe, { backgroundColor: palette.bg }]} edges={['top', 'bottom']}>
        <ScrollView contentContainerStyle={styles.successWrap}>
          <AppCard style={styles.successCard}>
            <View style={[styles.successIcon, { backgroundColor: palette.successSoft }]}>
              <CheckCircle2 size={36} color={palette.success} />
            </View>
            <AppBadge label={`Pedido #${transferSuccess.pedidoId}`} tone="success" />
            <Text style={[styles.successTitle, { color: palette.text }]}>
              ¡Pedido registrado con éxito!
            </Text>
            <Text style={[styles.successDesc, { color: palette.textMuted }]}>
              Tu pedido quedó pendiente de comprobante. Realizá la transferencia por{' '}
              <Text style={{ color: palette.text, fontFamily: Fonts.bold }}>
                {formatArsMoney(transferSuccess.total)}
              </Text>{' '}
              y envianos el comprobante por WhatsApp para iniciar producción.
            </Text>

            <View
              style={[
                styles.bankBox,
                { backgroundColor: palette.surface2, borderColor: palette.border },
              ]}>
              <Text style={[styles.bankLine, { color: palette.text }]}>
                {transferSuccess.instruccionesTransferencia ||
                  `Alias: ${bankConfig.alias} · CBU: ${bankConfig.cbu} · Titular: ${bankConfig.titular}`}
              </Text>
              <View style={styles.copyRow}>
                <Pressable
                  onPress={() => void handleCopy('alias', bankConfig.alias)}
                  style={[styles.copyBtn, { backgroundColor: palette.primarySoft }]}>
                  {copiedField === 'alias' ? (
                    <Check size={14} color={palette.success} />
                  ) : (
                    <Copy size={14} color={palette.primary} />
                  )}
                  <Text style={[styles.copyBtnText, { color: palette.primary }]}>
                    {copiedField === 'alias' ? '¡Alias copiado!' : 'Copiar Alias'}
                  </Text>
                </Pressable>
                <Pressable
                  onPress={() => void handleCopy('cbu', bankConfig.cbu)}
                  style={[styles.copyBtn, { backgroundColor: palette.primarySoft }]}>
                  {copiedField === 'cbu' ? (
                    <Check size={14} color={palette.success} />
                  ) : (
                    <Copy size={14} color={palette.primary} />
                  )}
                  <Text style={[styles.copyBtnText, { color: palette.primary }]}>
                    {copiedField === 'cbu' ? '¡CBU copiado!' : 'Copiar CBU'}
                  </Text>
                </Pressable>
              </View>
            </View>

            <AppButton
              label="Enviar comprobante por WhatsApp"
              icon={<MessageCircle size={18} color={palette.primaryContrast} />}
              onPress={() => void Linking.openURL(waUrl)}
              style={{ alignSelf: 'stretch' }}
            />
            <AppButton
              label="Volver al inicio"
              variant="secondary"
              onPress={() => router.replace('/')}
              style={{ alignSelf: 'stretch' }}
            />
          </AppCard>
        </ScrollView>
      </SafeAreaView>
    );
  }

  return (
    <SafeAreaView style={[styles.safe, { backgroundColor: palette.bg }]} edges={['top', 'bottom']}>
      <View style={[styles.header, { borderBottomColor: palette.border }]}>
        <Pressable
          onPress={() => router.back()}
          style={[styles.backBtn, { backgroundColor: palette.surface2, borderColor: palette.border }]}>
          <ArrowLeft size={18} color={palette.text} />
        </Pressable>
        <Text style={[styles.headerTitle, { color: palette.text }]}>Finalizar pedido</Text>
        <View style={{ width: 38 }} />
      </View>

      <KeyboardAvoidingView
        style={styles.flex}
        behavior={Platform.OS === 'ios' ? 'padding' : undefined}>
        <ScrollView contentContainerStyle={styles.content} keyboardShouldPersistTaps="handled">
          {errorMsg ? <ErrorBanner message={errorMsg} /> : null}

          {/* Resumen */}
          <AppCard style={styles.sectionCard}>
            <View style={styles.summaryTop}>
              <Text style={[styles.sectionTitle, { color: palette.text }]}>
                Resumen ({items.length} {items.length === 1 ? 'ítem' : 'ítems'})
              </Text>
              <Text style={[styles.totalValue, { color: palette.primary }]}>
                {formatArsMoney(total)}
              </Text>
            </View>
            {items.map((item, idx) => {
              const quoted = quoteQuery.data?.items[idx];
              const sub = quoted ? Number(quoted.subtotal) : item.precio * item.cantidad;
              return (
                <View key={item.cartItemId} style={styles.summaryLine}>
                  <Text style={[styles.summaryItemText, { color: palette.textMuted }]} numberOfLines={1}>
                    {item.cantidad} × {item.nombre}
                  </Text>
                  <Text style={[styles.summaryItemPrice, { color: palette.text }]}>
                    {formatArsMoney(sub)}
                  </Text>
                </View>
              );
            })}
          </AppCard>

          {/* Forma de entrega */}
          <AppCard style={styles.sectionCard}>
            <View style={styles.sectionHead}>
              <Truck size={17} color={palette.primary} />
              <Text style={[styles.sectionTitle, { color: palette.text }]}>Forma de entrega</Text>
            </View>

            {soloDigital ? (
              <View style={[styles.digitalNote, { backgroundColor: palette.primarySoft }]}>
                <Text style={[styles.digitalNoteText, { color: palette.primary }]}>
                  Entrega digital automática: al completar el 100% del pago se habilita la descarga
                  en &quot;Mi Perfil → Mis Descargas&quot;.
                </Text>
              </View>
            ) : (
              <View style={styles.optionsRow}>
                {(['RETIRO', 'ENVIO'] as FormaEntrega[]).map((opt) => {
                  const active = formaEntrega === opt;
                  return (
                    <Pressable
                      key={opt}
                      onPress={() => setFormaEntrega(opt)}
                      style={[
                        styles.optionTile,
                        {
                          backgroundColor: active ? palette.primarySoft : palette.surface2,
                          borderColor: active ? palette.primary : palette.border,
                        },
                      ]}>
                      <Text
                        style={[
                          styles.optionTileTitle,
                          { color: active ? palette.primary : palette.text },
                        ]}>
                        {opt === 'RETIRO' ? 'Retiro en taller' : 'Envío a domicilio'}
                      </Text>
                      <Text style={[styles.optionTileSub, { color: palette.textMuted }]}>
                        {opt === 'RETIRO' ? 'Resistencia, Chaco' : 'Coordinamos despacho'}
                      </Text>
                    </Pressable>
                  );
                })}
              </View>
            )}

            {formaEntrega === 'ENVIO' ? (
              <AppInput
                label="Dirección de envío *"
                value={direccionEntrega}
                onChangeText={setDireccionEntrega}
                placeholder="Calle, número, localidad..."
              />
            ) : null}

            <AppInput
              label="Notas del pedido (opcional)"
              value={notas}
              onChangeText={setNotas}
              placeholder="Ej: Horario preferido o indicaciones extra"
            />
          </AppCard>

          {/* Método de pago */}
          <AppCard style={styles.sectionCard}>
            <Text style={[styles.sectionTitle, { color: palette.text }]}>Método de pago</Text>
            <View style={styles.optionsRow}>
              <Pressable
                onPress={() => setMetodoPago('mercadopago')}
                style={[
                  styles.optionTile,
                  {
                    backgroundColor:
                      metodoPago === 'mercadopago' ? palette.primarySoft : palette.surface2,
                    borderColor: metodoPago === 'mercadopago' ? palette.primary : palette.border,
                  },
                ]}>
                <CreditCard
                  size={18}
                  color={metodoPago === 'mercadopago' ? palette.primary : palette.textMuted}
                />
                <Text
                  style={[
                    styles.optionTileTitle,
                    { color: metodoPago === 'mercadopago' ? palette.primary : palette.text },
                  ]}>
                  Mercado Pago
                </Text>
                <Text style={[styles.optionTileSub, { color: palette.textMuted }]}>
                  {soloDigital ? 'Pago 100% Total' : 'Seña 50% o Total'}
                </Text>
              </Pressable>

              <Pressable
                onPress={() => setMetodoPago('transferencia')}
                style={[
                  styles.optionTile,
                  {
                    backgroundColor:
                      metodoPago === 'transferencia' ? palette.primarySoft : palette.surface2,
                    borderColor:
                      metodoPago === 'transferencia' ? palette.primary : palette.border,
                  },
                ]}>
                <Building2
                  size={18}
                  color={metodoPago === 'transferencia' ? palette.primary : palette.textMuted}
                />
                <Text
                  style={[
                    styles.optionTileTitle,
                    { color: metodoPago === 'transferencia' ? palette.primary : palette.text },
                  ]}>
                  Transferencia
                </Text>
                <Text style={[styles.optionTileSub, { color: palette.textMuted }]}>
                  Alias / CBU + WA
                </Text>
              </Pressable>
            </View>

            {metodoPago === 'mercadopago' ? (
              <>
                {!token || !user ? (
                  <View
                    style={[
                      styles.loginWarning,
                      { backgroundColor: palette.warningSoft, borderColor: palette.warning },
                    ]}>
                    <Text style={[styles.loginWarningText, { color: palette.warning }]}>
                      Para pagar con Mercado Pago y seguir tu pedido necesitás iniciar sesión.
                    </Text>
                    <AppButton
                      label="Iniciar sesión ahora"
                      variant="primary"
                      icon={<LogIn size={16} color={palette.primaryContrast} />}
                      onPress={() => router.push('/(auth)/login')}
                    />
                  </View>
                ) : null}

                <View style={styles.optionsRow}>
                  {!soloDigital ? (
                    <Pressable
                      onPress={() => setTipoPagoMp('SENA_50')}
                      style={[
                        styles.optionTile,
                        {
                          backgroundColor:
                            tipoPagoMp === 'SENA_50' ? palette.accentSoft : palette.surface2,
                          borderColor: tipoPagoMp === 'SENA_50' ? palette.accent : palette.border,
                        },
                      ]}>
                      <Text
                        style={[
                          styles.optionTileTitle,
                          { color: tipoPagoMp === 'SENA_50' ? palette.accent : palette.text },
                        ]}>
                        Seña 50%
                      </Text>
                      <Text style={[styles.optionPrice, { color: palette.text }]}>
                        {formatArsMoney(montoSena50)}
                      </Text>
                    </Pressable>
                  ) : null}

                  <Pressable
                    onPress={() => setTipoPagoMp('TOTAL_100')}
                    style={[
                      styles.optionTile,
                      {
                        backgroundColor:
                          tipoPagoMp === 'TOTAL_100' ? palette.successSoft : palette.surface2,
                        borderColor:
                          tipoPagoMp === 'TOTAL_100' ? palette.success : palette.border,
                      },
                    ]}>
                    <Text
                      style={[
                        styles.optionTileTitle,
                        { color: tipoPagoMp === 'TOTAL_100' ? palette.success : palette.text },
                      ]}>
                      Total 100%
                    </Text>
                    <Text style={[styles.optionPrice, { color: palette.text }]}>
                      {formatArsMoney(total)}
                    </Text>
                  </Pressable>
                </View>
              </>
            ) : (
              <View style={styles.transferSection}>
                <View
                  style={[
                    styles.bankBox,
                    { backgroundColor: palette.surface2, borderColor: palette.border },
                  ]}>
                  <Text style={[styles.bankLine, { color: palette.text }]}>
                    <Text style={{ fontFamily: Fonts.bold }}>Titular:</Text> {bankConfig.titular}
                  </Text>
                  <Text style={[styles.bankLine, { color: palette.text }]}>
                    <Text style={{ fontFamily: Fonts.bold }}>Banco:</Text> {bankConfig.banco}
                  </Text>
                  <Text style={[styles.bankLine, { color: palette.text }]}>
                    <Text style={{ fontFamily: Fonts.bold }}>Alias:</Text> {bankConfig.alias}
                  </Text>
                  <Text style={[styles.bankLine, { color: palette.text }]}>
                    <Text style={{ fontFamily: Fonts.bold }}>CBU:</Text> {bankConfig.cbu}
                  </Text>

                  <View style={styles.copyRow}>
                    <Pressable
                      onPress={() => void handleCopy('alias', bankConfig.alias)}
                      style={[styles.copyBtn, { backgroundColor: palette.primarySoft }]}>
                      {copiedField === 'alias' ? (
                        <Check size={14} color={palette.success} />
                      ) : (
                        <Copy size={14} color={palette.primary} />
                      )}
                      <Text style={[styles.copyBtnText, { color: palette.primary }]}>
                        {copiedField === 'alias' ? '¡Alias copiado!' : 'Copiar Alias'}
                      </Text>
                    </Pressable>

                    <Pressable
                      onPress={() => void handleCopy('cbu', bankConfig.cbu)}
                      style={[styles.copyBtn, { backgroundColor: palette.primarySoft }]}>
                      {copiedField === 'cbu' ? (
                        <Check size={14} color={palette.success} />
                      ) : (
                        <Copy size={14} color={palette.primary} />
                      )}
                      <Text style={[styles.copyBtnText, { color: palette.primary }]}>
                        {copiedField === 'cbu' ? '¡CBU copiado!' : 'Copiar CBU'}
                      </Text>
                    </Pressable>
                  </View>
                </View>

                <AppInput
                  label="Nombre y apellido *"
                  value={nombreContacto}
                  onChangeText={setNombreContacto}
                  placeholder="Tu nombre completo"
                  autoCapitalize="words"
                />
                <AppInput
                  label="WhatsApp de contacto *"
                  value={telefonoContacto}
                  onChangeText={setTelefonoContacto}
                  placeholder="Ej: 3624..."
                  keyboardType="phone-pad"
                />
              </View>
            )}
          </AppCard>
        </ScrollView>
      </KeyboardAvoidingView>

      <View
        style={[
          styles.footerBar,
          { backgroundColor: palette.surface, borderTopColor: palette.border },
        ]}>
        <AppButton
          label={
            metodoPago === 'transferencia'
              ? `Confirmar transferencia (${formatArsMoney(total)})`
              : tipoPagoMp === 'SENA_50'
                ? `Pagar Seña 50% (${formatArsMoney(montoSena50)})`
                : `Pagar 100% Total (${formatArsMoney(total)})`
          }
          loading={submitting}
          disabled={metodoPago === 'mercadopago' && (!token || !user)}
          onPress={() => void handleConfirmOrder()}
        />
      </View>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safe: { flex: 1 },
  flex: { flex: 1 },
  header: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    paddingHorizontal: SpacingScale.lg,
    paddingVertical: 10,
    borderBottomWidth: 1,
  },
  backBtn: {
    width: 38,
    height: 38,
    borderRadius: 19,
    borderWidth: 1,
    alignItems: 'center',
    justifyContent: 'center',
  },
  headerTitle: { ...Typography.headlineSm },
  content: {
    padding: SpacingScale.lg,
    gap: SpacingScale.md,
    paddingBottom: 28,
  },
  sectionCard: { gap: SpacingScale.md },
  sectionHead: { flexDirection: 'row', alignItems: 'center', gap: 8 },
  sectionTitle: { ...Typography.headlineSm },
  summaryTop: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
  },
  totalValue: { fontFamily: Fonts.bold, fontSize: 20, ...Typography.tabular },
  summaryLine: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    gap: 10,
  },
  summaryItemText: { flex: 1, fontFamily: Fonts.regular, fontSize: 13 },
  summaryItemPrice: { fontFamily: Fonts.semiBold, fontSize: 13, ...Typography.tabular },
  optionsRow: { flexDirection: 'row', gap: SpacingScale.sm },
  optionTile: {
    flex: 1,
    borderRadius: Radii.md,
    borderWidth: 1.5,
    padding: 12,
    gap: 4,
  },
  optionTileTitle: { fontFamily: Fonts.bold, fontSize: 14 },
  optionTileSub: { fontFamily: Fonts.regular, fontSize: 11 },
  optionPrice: { fontFamily: Fonts.bold, fontSize: 16, marginTop: 2, ...Typography.tabular },
  digitalNote: { padding: 12, borderRadius: Radii.md },
  digitalNoteText: { fontFamily: Fonts.semiBold, fontSize: 13, lineHeight: 18 },
  loginWarning: {
    padding: 12,
    borderRadius: Radii.md,
    borderWidth: 1,
    gap: 10,
  },
  loginWarningText: { fontFamily: Fonts.semiBold, fontSize: 13, lineHeight: 18 },
  transferSection: { gap: SpacingScale.md },
  bankBox: {
    padding: 12,
    borderRadius: Radii.md,
    borderWidth: 1,
    gap: 6,
  },
  bankLine: { fontFamily: Fonts.regular, fontSize: 13, lineHeight: 19 },
  copyRow: { flexDirection: 'row', gap: 8, marginTop: 6 },
  copyBtn: {
    flex: 1,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    gap: 6,
    paddingVertical: 9,
    borderRadius: Radii.sm,
  },
  copyBtnText: { fontFamily: Fonts.semiBold, fontSize: 12 },
  footerBar: {
    padding: SpacingScale.lg,
    borderTopWidth: 1,
  },
  successWrap: {
    padding: SpacingScale.lg,
    flexGrow: 1,
    justifyContent: 'center',
  },
  successCard: {
    alignItems: 'center',
    gap: SpacingScale.md,
  },
  successIcon: {
    width: 68,
    height: 68,
    borderRadius: 34,
    alignItems: 'center',
    justifyContent: 'center',
  },
  successTitle: { ...Typography.headlineLg, textAlign: 'center' },
  successDesc: { ...Typography.bodyMd, textAlign: 'center' },
});
