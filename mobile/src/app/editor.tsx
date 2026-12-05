import { useQuery } from '@tanstack/react-query';
import * as ImagePicker from 'expo-image-picker';
import { useRouter } from 'expo-router';
import {
  AlignCenter,
  ArrowLeft,
  Check,
  ImagePlus,
  RotateCcw,
  RotateCw,
  ShoppingBag,
  Trash2,
} from 'lucide-react-native';
import { useEffect, useMemo, useState } from 'react';
import {
  Alert,
  Pressable,
  ScrollView,
  StyleSheet,
  Text,
  useWindowDimensions,
  View,
} from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';

import { fetchTarifasPublicas } from '@/api/endpoints';
import type { CaraDiseno, CheckoutArchivoItem, TarifaPublicaDto } from '@/api/types';
import { AppBadge, AppButton, AppCard, AppInput, ErrorBanner, LoadingState } from '@/components/ui';
import { formatArsMoney } from '@/features/catalogo/catalogLogic';
import { MockupCanvas } from '@/features/editor/MockupCanvas';
import {
  calcularDpiFisico,
  calcularEscalaBloqueadaPorTarifa,
  calcularGeometriaNormalizada,
  clasificarCalidadDpi,
  isDobleCaraTarifa,
  limitarPosicionEnZona,
  MOCKUPS_CONFIG,
  normalizarAngulo,
  obtenerZonaPx,
  type MockupConfig,
} from '@/features/editor/math/editorEscalas';
import {
  subirDisenoDobleCara,
  subirDisenoSimple,
  validarArchivoDisenoLocal,
  type LocalDesignFile,
} from '@/features/editor/uploadService';
import { useCartStore } from '@/stores/cartStore';
import { useEditorDraftStore } from '@/stores/editorDraftStore';
import { useAppTheme } from '@/theme/ThemeProvider';
import { Fonts, Radii, SpacingScale, Typography } from '@/theme/tokens';

type SideKey = 'FRENTE' | 'ESPALDA';

interface SideWorkspace {
  localFile: LocalDesignFile | null;
  previewUri: string | null;
  imgWidth: number;
  imgHeight: number;
  centerX: number;
  centerY: number;
  angleDeg: number;
  uploadedStorageKey: string | null;
  uploadedName: string | null;
  uploadedContentType: string | null;
  uploadedSizeBytes: number | null;
}

function createEmptyWorkspace(config: MockupConfig, canvasSize: number): SideWorkspace {
  const zona = obtenerZonaPx(config, canvasSize);
  return {
    localFile: null,
    previewUri: null,
    imgWidth: 0,
    imgHeight: 0,
    centerX: zona.left + zona.width / 2,
    centerY: zona.top + zona.height / 2,
    angleDeg: 0,
    uploadedStorageKey: null,
    uploadedName: null,
    uploadedContentType: null,
    uploadedSizeBytes: null,
  };
}

export default function EditorDisenoScreen() {
  const router = useRouter();
  const { width: windowWidth } = useWindowDimensions();
  const { palette } = useAppTheme();

  const draft = useEditorDraftStore((s) => s.draft);
  const clearDraft = useEditorDraftStore((s) => s.clearDraft);
  const upsertItem = useCartStore((s) => s.upsertItem);

  const canvasSize = Math.min(Math.max(280, Math.round(windowWidth - 32)), 360);

  const tarifasQuery = useQuery({
    queryKey: ['tarifas-publicas'],
    queryFn: () => fetchTarifasPublicas(),
  });

  const esTaza = Boolean(draft?.taza && !draft?.remera);
  const esTextil = Boolean(draft && !esTaza);

  const availableTarifas = useMemo(() => {
    if (!draft || esTaza) return [];
    const list = tarifasQuery.data ?? [];
    if (draft.tecnica === 'NONE') return list;
    return list.filter((t) => t.tecnica === draft.tecnica);
  }, [draft, esTaza, tarifasQuery.data]);

  const [selectedTarifaId, setSelectedTarifaId] = useState<number | null>(
    draft?.tarifaEstampadoId ?? null
  );
  const [activeSide, setActiveSide] = useState<SideKey>('FRENTE');
  const [notas, setNotas] = useState(draft?.notas ?? '');
  const [saving, setSaving] = useState(false);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const [workspaces, setWorkspaces] = useState<Record<SideKey, SideWorkspace>>(() => ({
    FRENTE: createEmptyWorkspace(
      esTaza ? MOCKUPS_CONFIG.TAZA : MOCKUPS_CONFIG.REMERA_FRENTE,
      canvasSize
    ),
    ESPALDA: createEmptyWorkspace(MOCKUPS_CONFIG.REMERA_ESPALDA, canvasSize),
  }));

  // Restaurar archivos ya existentes si estamos editando un item del carrito
  useEffect(() => {
    if (!draft || draft.archivosExistentes.length === 0) return;

    const hydrateSide = (archivo: CheckoutArchivoItem | undefined, config: MockupConfig): SideWorkspace => {
      const base = createEmptyWorkspace(config, canvasSize);
      if (!archivo) return base;
      const zona = obtenerZonaPx(config, canvasSize);
      const posX =
        archivo.posXPct != null ? zona.left + (archivo.posXPct / 100) * zona.width : base.centerX;
      const posY =
        archivo.posYPct != null ? zona.top + (archivo.posYPct / 100) * zona.height : base.centerY;
      return {
        ...base,
        previewUri: archivo.localPreviewUri ?? null,
        imgWidth: 1600,
        imgHeight: 1600,
        centerX: posX,
        centerY: posY,
        angleDeg: archivo.anguloGrados ?? 0,
        uploadedStorageKey: archivo.storageKey,
        uploadedName: archivo.nombreOriginal,
        uploadedContentType: archivo.contentType,
        uploadedSizeBytes: archivo.tamanoBytes,
      };
    };

    const frenteArch = draft.archivosExistentes.find(
      (a) => a.cara === 'FRENTE' || a.cara === 'UNICA'
    );
    const espaldaArch = draft.archivosExistentes.find((a) => a.cara === 'ESPALDA');

    setWorkspaces({
      FRENTE: hydrateSide(
        frenteArch,
        esTaza ? MOCKUPS_CONFIG.TAZA : MOCKUPS_CONFIG.REMERA_FRENTE
      ),
      ESPALDA: hydrateSide(espaldaArch, MOCKUPS_CONFIG.REMERA_ESPALDA),
    });
  }, [draft, esTaza, canvasSize]);

  // Seleccionar tarifa inicial automáticamente
  useEffect(() => {
    if (availableTarifas.length > 0) {
      const exists = availableTarifas.some((t) => t.id === selectedTarifaId);
      if (!exists) {
        setSelectedTarifaId(availableTarifas[0].id);
      }
    }
  }, [availableTarifas, selectedTarifaId]);

  const selectedTarifa: TarifaPublicaDto | null = useMemo(
    () => availableTarifas.find((t) => t.id === selectedTarifaId) ?? null,
    [availableTarifas, selectedTarifaId]
  );

  const requiereDosCaras = isDobleCaraTarifa(selectedTarifa);

  const activeMockupConfig: MockupConfig = esTaza
    ? MOCKUPS_CONFIG.TAZA
    : activeSide === 'ESPALDA'
      ? MOCKUPS_CONFIG.REMERA_ESPALDA
      : MOCKUPS_CONFIG.REMERA_FRENTE;

  const activeZonaPx = useMemo(
    () => obtenerZonaPx(activeMockupConfig, canvasSize),
    [activeMockupConfig, canvasSize]
  );

  const currentWs = workspaces[activeSide];

  const scaleInfo = useMemo(() => {
    if (!currentWs.previewUri || currentWs.imgWidth <= 0 || currentWs.imgHeight <= 0) {
      return null;
    }
    return calcularEscalaBloqueadaPorTarifa(
      currentWs.imgWidth,
      currentWs.imgHeight,
      selectedTarifa,
      activeMockupConfig,
      canvasSize
    );
  }, [currentWs.previewUri, currentWs.imgWidth, currentWs.imgHeight, selectedTarifa, activeMockupConfig, canvasSize]);

  const scaledW = scaleInfo ? currentWs.imgWidth * scaleInfo.scaleLocked : 0;
  const scaledH = scaleInfo ? currentWs.imgHeight * scaleInfo.scaleLocked : 0;

  // Re-acotar la posición si el usuario cambia de tarifa/tamaño
  useEffect(() => {
    if (!currentWs.previewUri || scaledW <= 0 || scaledH <= 0) return;
    const clamped = limitarPosicionEnZona(
      currentWs.centerX,
      currentWs.centerY,
      scaledW,
      scaledH,
      currentWs.angleDeg,
      activeZonaPx
    );
    if (
      Math.abs(clamped.left - currentWs.centerX) > 0.5 ||
      Math.abs(clamped.top - currentWs.centerY) > 0.5
    ) {
      setWorkspaces((prev) => ({
        ...prev,
        [activeSide]: {
          ...prev[activeSide],
          centerX: clamped.left,
          centerY: clamped.top,
        },
      }));
    }
  }, [activeSide, activeZonaPx, currentWs.angleDeg, currentWs.centerX, currentWs.centerY, currentWs.previewUri, scaledH, scaledW]);

  const activeDpi = useMemo(() => {
    if (!currentWs.previewUri || scaledW <= 0) return 0;
    return calcularDpiFisico(
      currentWs.imgWidth,
      scaledW,
      activeZonaPx.width,
      activeMockupConfig.cmAncho
    );
  }, [currentWs.previewUri, currentWs.imgWidth, scaledW, activeZonaPx.width, activeMockupConfig.cmAncho]);

  const dpiQuality = activeDpi > 0 ? clasificarCalidadDpi(activeDpi) : null;

  const activeGeometry = useMemo(() => {
    if (!currentWs.previewUri || scaledW <= 0 || scaledH <= 0) return null;
    return calcularGeometriaNormalizada({
      left: currentWs.centerX,
      top: currentWs.centerY,
      scaledW,
      scaledH,
      angle: currentWs.angleDeg,
      zonaPx: activeZonaPx,
      cmAncho: activeMockupConfig.cmAncho,
      cmAlto: activeMockupConfig.cmAlto,
      dpi: activeDpi,
    });
  }, [currentWs, scaledW, scaledH, activeZonaPx, activeMockupConfig, activeDpi]);

  if (!draft) {
    return (
      <SafeAreaView style={[styles.safe, { backgroundColor: palette.bg }]}>
        <View style={styles.emptyWrap}>
          <ErrorBanner message="Elegí un producto personalizable del catálogo antes de abrir el editor." />
          <AppButton
            label="Ir a Personalizar"
            onPress={() => router.replace({ pathname: '/(tabs)/catalogo', params: { modo: 'PERSONALIZAR' } })}
          />
        </View>
      </SafeAreaView>
    );
  }

  if (tarifasQuery.isPending && esTextil) {
    return (
      <SafeAreaView style={[styles.safe, { backgroundColor: palette.bg }]}>
        <LoadingState label="Preparando editor de estampas..." />
      </SafeAreaView>
    );
  }

  const updateCurrentWorkspace = (updater: (ws: SideWorkspace) => SideWorkspace) => {
    setWorkspaces((prev) => ({
      ...prev,
      [activeSide]: updater(prev[activeSide]),
    }));
  };

  const handlePickImage = async () => {
    setErrorMsg(null);
    const perm = await ImagePicker.requestMediaLibraryPermissionsAsync();
    if (!perm.granted) {
      setErrorMsg('Habilitá el permiso de Fotos para elegir tu imagen de diseño.');
      return;
    }

    const result = await ImagePicker.launchImageLibraryAsync({
      mediaTypes: ['images'],
      quality: 0.92,
      exif: false,
      preferredAssetRepresentationMode:
        ImagePicker.UIImagePickerPreferredAssetRepresentationMode.Compatible,
    });

    if (result.canceled || !result.assets?.[0]) {
      return;
    }

    const asset = result.assets[0];
    const localFile: LocalDesignFile = {
      uri: asset.uri,
      fileName: asset.fileName ?? `diseno-${activeSide.toLowerCase()}.jpg`,
      mimeType: asset.mimeType ?? 'image/jpeg',
      fileSize: asset.fileSize ?? null,
    };

    try {
      validarArchivoDisenoLocal(localFile);
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : 'Formato o tamaño de imagen no permitido.');
      return;
    }

    const zona = obtenerZonaPx(activeMockupConfig, canvasSize);
    updateCurrentWorkspace((ws) => ({
      ...ws,
      localFile,
      previewUri: asset.uri,
      imgWidth: asset.width > 0 ? asset.width : 1200,
      imgHeight: asset.height > 0 ? asset.height : 1200,
      centerX: zona.left + zona.width / 2,
      centerY: zona.top + zona.height / 2,
      angleDeg: 0,
      uploadedStorageKey: null,
      uploadedName: null,
      uploadedContentType: null,
      uploadedSizeBytes: null,
    }));
  };

  const handleRotateBy = (delta: number) => {
    if (!currentWs.previewUri) return;
    const nextAngle = normalizarAngulo(currentWs.angleDeg + delta);
    const clamped = limitarPosicionEnZona(
      currentWs.centerX,
      currentWs.centerY,
      scaledW,
      scaledH,
      nextAngle,
      activeZonaPx
    );
    updateCurrentWorkspace((ws) => ({
      ...ws,
      angleDeg: nextAngle,
      centerX: clamped.left,
      centerY: clamped.top,
    }));
  };

  const handleResetRotation = () => {
    if (!currentWs.previewUri) return;
    const clamped = limitarPosicionEnZona(
      currentWs.centerX,
      currentWs.centerY,
      scaledW,
      scaledH,
      0,
      activeZonaPx
    );
    updateCurrentWorkspace((ws) => ({
      ...ws,
      angleDeg: 0,
      centerX: clamped.left,
      centerY: clamped.top,
    }));
  };

  const handleCenterDesign = () => {
    if (!currentWs.previewUri) return;
    updateCurrentWorkspace((ws) => ({
      ...ws,
      centerX: activeZonaPx.left + activeZonaPx.width / 2,
      centerY: activeZonaPx.top + activeZonaPx.height / 2,
    }));
  };

  const handleRemoveDesign = () => {
    setWorkspaces((prev) => ({
      ...prev,
      [activeSide]: createEmptyWorkspace(activeMockupConfig, canvasSize),
    }));
  };

  const computeGeometryForSide = (side: SideKey, ws: SideWorkspace) => {
    const cfg = esTaza
      ? MOCKUPS_CONFIG.TAZA
      : side === 'ESPALDA'
        ? MOCKUPS_CONFIG.REMERA_ESPALDA
        : MOCKUPS_CONFIG.REMERA_FRENTE;
    const zona = obtenerZonaPx(cfg, canvasSize);
    const scale = calcularEscalaBloqueadaPorTarifa(
      ws.imgWidth || 1200,
      ws.imgHeight || 1200,
      selectedTarifa,
      cfg,
      canvasSize
    );
    const sW = (ws.imgWidth || 1200) * scale.scaleLocked;
    const sH = (ws.imgHeight || 1200) * scale.scaleLocked;
    const dpi = calcularDpiFisico(ws.imgWidth || 1200, sW, zona.width, cfg.cmAncho);
    return calcularGeometriaNormalizada({
      left: ws.centerX,
      top: ws.centerY,
      scaledW: sW,
      scaledH: sH,
      angle: ws.angleDeg,
      zonaPx: zona,
      cmAncho: cfg.cmAncho,
      cmAlto: cfg.cmAlto,
      dpi,
    });
  };

  const handleSaveToCart = async () => {
    setErrorMsg(null);
    const wsFrente = workspaces.FRENTE;
    const wsEspalda = workspaces.ESPALDA;
    const hasFrente = Boolean(wsFrente.localFile || wsFrente.uploadedStorageKey);
    const hasEspalda = Boolean(wsEspalda.localFile || wsEspalda.uploadedStorageKey);

    if (requiereDosCaras && (!hasFrente || !hasEspalda)) {
      setErrorMsg(
        'La tarifa seleccionada (Frente + Espalda) requiere subir un diseño en ambas caras.'
      );
      return;
    }

    if (!hasFrente && !hasEspalda) {
      setErrorMsg('Subí al menos un diseño antes de agregar la prenda al carrito.');
      return;
    }

    setSaving(true);
    try {
      const archivos: CheckoutArchivoItem[] = [];

      if (esTextil && hasFrente && hasEspalda && wsFrente.localFile && wsEspalda.localFile) {
        const res = await subirDisenoDobleCara(wsFrente.localFile, wsEspalda.localFile);
        const geomF = computeGeometryForSide('FRENTE', wsFrente);
        const geomE = computeGeometryForSide('ESPALDA', wsEspalda);
        archivos.push(
          {
            cara: 'FRENTE',
            storageKey: res.frente.storageKey,
            nombreOriginal: res.frente.nombreOriginal,
            contentType: res.frente.contentType,
            tamanoBytes: res.frente.tamanoBytes,
            ...geomF,
            localPreviewUri: wsFrente.previewUri,
          },
          {
            cara: 'ESPALDA',
            storageKey: res.espalda.storageKey,
            nombreOriginal: res.espalda.nombreOriginal,
            contentType: res.espalda.contentType,
            tamanoBytes: res.espalda.tamanoBytes,
            ...geomE,
            localPreviewUri: wsEspalda.previewUri,
          }
        );
      } else {
        const sidesToProcess: { side: SideKey; cara: CaraDiseno; ws: SideWorkspace }[] = [];
        if (hasFrente) {
          sidesToProcess.push({
            side: 'FRENTE',
            cara: esTaza ? 'UNICA' : 'FRENTE',
            ws: wsFrente,
          });
        }
        if (esTextil && hasEspalda) {
          sidesToProcess.push({
            side: 'ESPALDA',
            cara: 'ESPALDA',
            ws: wsEspalda,
          });
        }

        for (const entry of sidesToProcess) {
          const geom = computeGeometryForSide(entry.side, entry.ws);
          if (entry.ws.localFile) {
            const uploaded = await subirDisenoSimple(entry.ws.localFile, entry.cara);
            archivos.push({
              cara: entry.cara,
              storageKey: uploaded.storageKey,
              nombreOriginal: uploaded.nombreOriginal,
              contentType: uploaded.contentType,
              tamanoBytes: uploaded.tamanoBytes,
              ...geom,
              localPreviewUri: entry.ws.previewUri,
            });
          } else if (entry.ws.uploadedStorageKey) {
            archivos.push({
              cara: entry.cara,
              storageKey: entry.ws.uploadedStorageKey,
              nombreOriginal: entry.ws.uploadedName ?? 'diseno.png',
              contentType: entry.ws.uploadedContentType,
              tamanoBytes: entry.ws.uploadedSizeBytes,
              ...geom,
              localPreviewUri: entry.ws.previewUri,
            });
          }
        }
      }

      const precioFinal = draft.precioBase + (selectedTarifa?.precioTramo1 ?? 0);

      upsertItem({
        cartItemId: draft.cartItemId,
        productId: draft.productId,
        nombre: draft.nombre,
        precioBase: draft.precioBase,
        precio: precioFinal,
        precioMayorista: draft.precioMayorista,
        cantidadMinimaMayorista: draft.cantidadMinimaMayorista,
        cantidad: draft.cantidad,
        tipo: draft.tipo,
        categoriaComercial: draft.categoriaComercial,
        tecnica: draft.tecnica,
        tarifaEstampadoId: selectedTarifa ? selectedTarifa.id : draft.tarifaEstampadoId,
        nombreEstampa: selectedTarifa?.nombreEstampa ?? draft.nombreEstampa ?? null,
        medidaCm: selectedTarifa?.medidaCm ?? draft.medidaCm ?? null,
        insumoBaseId: draft.insumoBaseId,
        color: draft.color,
        talle: draft.talle,
        foto: draft.foto,
        personalizable: true,
        sinEstampa: false,
        disponibleBajoProduccion: draft.disponibleBajoProduccion,
        notas: notas.trim(),
        archivos,
      });

      clearDraft();
      router.replace('/(tabs)/carrito');
    } catch (err) {
      const msg =
        err instanceof Error ? err.message : 'No se pudo subir el diseño al servidor.';
      setErrorMsg(msg);
      Alert.alert('Error al guardar diseño', msg);
    } finally {
      setSaving(false);
    }
  };

  const hasFrente = Boolean(workspaces.FRENTE.previewUri || workspaces.FRENTE.uploadedStorageKey);
  const hasEspalda = Boolean(workspaces.ESPALDA.previewUri || workspaces.ESPALDA.uploadedStorageKey);

  return (
    <SafeAreaView style={[styles.safe, { backgroundColor: palette.bg }]} edges={['top', 'bottom']}>
      {/* Top Bar */}
      <View style={[styles.header, { borderBottomColor: palette.border }]}>
        <Pressable
          onPress={() => router.back()}
          style={[styles.backBtn, { backgroundColor: palette.surface2, borderColor: palette.border }]}>
          <ArrowLeft size={18} color={palette.text} />
        </Pressable>
        <View style={styles.headerCopy}>
          <Text style={[styles.headerTitle, { color: palette.text }]} numberOfLines={1}>
            {draft.nombre}
          </Text>
          <Text style={[styles.headerMeta, { color: palette.textMuted }]} numberOfLines={1}>
            {[
              draft.tecnica !== 'NONE' ? draft.tecnica : null,
              draft.color,
              draft.talle ? `Talle ${draft.talle}` : null,
              `${draft.cantidad} u.`,
            ]
              .filter(Boolean)
              .join(' · ')}
          </Text>
        </View>
        <Text style={[styles.headerPrice, { color: palette.primary }]}>
          {formatArsMoney(draft.precioBase + (selectedTarifa?.precioTramo1 ?? 0))}
        </Text>
      </View>

      <ScrollView contentContainerStyle={styles.scrollContent} keyboardShouldPersistTaps="handled">
        {errorMsg ? <ErrorBanner message={errorMsg} /> : null}

        {/* Selector de Tarifa / Tamaño de Estampa */}
        {availableTarifas.length > 0 ? (
          <View style={styles.section}>
            <Text style={[styles.sectionLabel, { color: palette.text }]}>
              Tamaño de estampa (escala bloqueada)
            </Text>
            <ScrollView
              horizontal
              showsHorizontalScrollIndicator={false}
              contentContainerStyle={styles.tarifaRow}>
              {availableTarifas.map((tarifa) => {
                const active = tarifa.id === selectedTarifa?.id;
                return (
                  <Pressable
                    key={tarifa.id}
                    onPress={() => setSelectedTarifaId(tarifa.id)}
                    style={[
                      styles.tarifaChip,
                      {
                        backgroundColor: active ? palette.primary : palette.surface,
                        borderColor: active ? palette.primary : palette.border,
                      },
                    ]}>
                    <Text
                      style={[
                        styles.tarifaName,
                        { color: active ? palette.primaryContrast : palette.text },
                      ]}>
                      {tarifa.nombreEstampa}
                    </Text>
                    <Text
                      style={[
                        styles.tarifaMeta,
                        { color: active ? 'rgba(255,255,255,0.88)' : palette.textMuted },
                      ]}>
                      {tarifa.medidaCm ? `${tarifa.medidaCm} cm · ` : ''}+
                      {formatArsMoney(tarifa.precioTramo1)} estampa
                    </Text>
                  </Pressable>
                );
              })}
            </ScrollView>
          </View>
        ) : null}

        {/* Selector de Caras (FRENTE / ESPALDA) */}
        {esTextil ? (
          <View style={styles.faceTabsRow}>
            {(['FRENTE', 'ESPALDA'] as SideKey[]).map((side) => {
              const active = activeSide === side;
              const designed = side === 'FRENTE' ? hasFrente : hasEspalda;
              return (
                <Pressable
                  key={side}
                  onPress={() => setActiveSide(side)}
                  style={[
                    styles.faceTab,
                    {
                      backgroundColor: active ? palette.primarySoft : palette.surface,
                      borderColor: active ? palette.primary : palette.border,
                    },
                  ]}>
                  <Text
                    style={[
                      styles.faceTabText,
                      { color: active ? palette.primary : palette.text },
                    ]}>
                    {side === 'FRENTE' ? 'Frente' : 'Espalda'}
                  </Text>
                  {designed ? <Check size={14} color={palette.success} /> : null}
                </Pressable>
              );
            })}
          </View>
        ) : null}

        {requiereDosCaras ? (
          <Text style={[styles.doubleFaceHint, { color: palette.accent }]}>
            Esta tarifa requiere subir un diseño en Frente y otro en Espalda.
          </Text>
        ) : null}

        {/* Canvas Táctil Nativo */}
        <MockupCanvas
          canvasSize={canvasSize}
          mockupConfig={activeMockupConfig}
          zonaPx={activeZonaPx}
          designUri={currentWs.previewUri}
          scaledW={scaledW}
          scaledH={scaledH}
          centerX={currentWs.centerX}
          centerY={currentWs.centerY}
          angleDeg={currentWs.angleDeg}
          onPickImagePress={() => void handlePickImage()}
          onTransformEnd={(next) => {
            updateCurrentWorkspace((ws) => ({
              ...ws,
              centerX: next.centerX,
              centerY: next.centerY,
              angleDeg: next.angleDeg,
            }));
          }}
        />

        {/* Aviso si ya existe diseño subido sin vista previa local */}
        {!currentWs.previewUri && currentWs.uploadedStorageKey ? (
          <AppCard style={styles.metricsCard}>
            <AppBadge label={`Archivo guardado: ${currentWs.uploadedName ?? 'diseño'}`} tone="success" />
            <Text style={[styles.gestureHint, { color: palette.textMuted }]}>
              Este diseño ya está subido en el servidor. Podés conservarlo o elegir una imagen nueva para reemplazarlo.
            </Text>
          </AppCard>
        ) : null}

        {/* Métricas en vivo: DPI + Dimensiones físicas + Ángulo */}
        {activeGeometry && dpiQuality ? (
          <AppCard style={styles.metricsCard}>
            <View style={styles.metricsTop}>
              <AppBadge
                label={dpiQuality.texto}
                tone={
                  dpiQuality.clase === 'excelente'
                    ? 'success'
                    : dpiQuality.clase === 'buena'
                      ? 'warning'
                      : 'danger'
                }
              />
            </View>
            <View style={styles.metricsRow}>
              <Text style={[styles.metricItem, { color: palette.textMuted }]}>
                Tamaño real:{' '}
                <Text style={{ color: palette.text, fontFamily: Fonts.bold }}>
                  {activeGeometry.anchoCm} × {activeGeometry.altoCm} cm
                </Text>
              </Text>
              <Text style={[styles.metricItem, { color: palette.textMuted }]}>
                Rotación:{' '}
                <Text style={{ color: palette.text, fontFamily: Fonts.bold }}>
                  {activeGeometry.anguloGrados}°
                </Text>
              </Text>
            </View>
            <Text style={[styles.gestureHint, { color: palette.textMuted }]}>
              Arrastrá con 1 dedo para ubicar · Girá con 2 dedos o usá los botones rápidos.
            </Text>
          </AppCard>
        ) : null}

        {/* Controles táctiles rápidos */}
        <AppCard style={styles.toolsCard}>
          <AppButton
            label={currentWs.previewUri ? 'Cambiar imagen de esta cara' : 'Elegir imagen de la galería'}
            variant="secondary"
            icon={<ImagePlus size={17} color={palette.text} />}
            onPress={() => void handlePickImage()}
          />

          {currentWs.previewUri ? (
            <View style={styles.toolBtnsGrid}>
              <Pressable
                onPress={handleCenterDesign}
                style={[styles.toolBtn, { backgroundColor: palette.surface2, borderColor: palette.border }]}>
                <AlignCenter size={16} color={palette.text} />
                <Text style={[styles.toolBtnText, { color: palette.text }]}>Centrar</Text>
              </Pressable>

              <Pressable
                onPress={() => handleRotateBy(-15)}
                style={[styles.toolBtn, { backgroundColor: palette.surface2, borderColor: palette.border }]}>
                <RotateCcw size={16} color={palette.text} />
                <Text style={[styles.toolBtnText, { color: palette.text }]}>-15°</Text>
              </Pressable>

              <Pressable
                onPress={() => handleRotateBy(15)}
                style={[styles.toolBtn, { backgroundColor: palette.surface2, borderColor: palette.border }]}>
                <RotateCw size={16} color={palette.text} />
                <Text style={[styles.toolBtnText, { color: palette.text }]}>+15°</Text>
              </Pressable>

              <Pressable
                onPress={handleResetRotation}
                style={[styles.toolBtn, { backgroundColor: palette.surface2, borderColor: palette.border }]}>
                <Text style={[styles.toolBtnText, { color: palette.text }]}>0°</Text>
              </Pressable>

              <Pressable
                onPress={handleRemoveDesign}
                style={[
                  styles.toolBtn,
                  { backgroundColor: palette.dangerSoft, borderColor: palette.danger },
                ]}>
                <Trash2 size={16} color={palette.danger} />
                <Text style={[styles.toolBtnText, { color: palette.danger }]}>Quitar</Text>
              </Pressable>
            </View>
          ) : null}

          <AppInput
            label="Notas para el taller (opcional)"
            value={notas}
            onChangeText={setNotas}
            placeholder="Ej: Centrar arriba en el pecho, sin fondo..."
          />
        </AppCard>
      </ScrollView>

      {/* Sticky Footer CTA */}
      <View
        style={[
          styles.footerBar,
          { backgroundColor: palette.surface, borderTopColor: palette.border },
        ]}>
        <AppButton
          label={
            draft.isEditingCartItem
              ? 'Guardar cambios en el carrito'
              : 'Guardar diseño e ir al carrito'
          }
          variant="primary"
          loading={saving}
          icon={<ShoppingBag size={18} color={palette.primaryContrast} />}
          onPress={() => void handleSaveToCart()}
        />
      </View>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safe: { flex: 1 },
  emptyWrap: { padding: SpacingScale.lg, gap: SpacingScale.md },
  header: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: SpacingScale.sm,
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
  headerCopy: { flex: 1 },
  headerTitle: { fontFamily: Fonts.bold, fontSize: 15 },
  headerMeta: { fontFamily: Fonts.regular, fontSize: 12, marginTop: 1 },
  headerPrice: { fontFamily: Fonts.bold, fontSize: 16, ...Typography.tabular },
  scrollContent: {
    padding: SpacingScale.lg,
    gap: SpacingScale.md,
    paddingBottom: 24,
  },
  section: { gap: 8 },
  sectionLabel: { fontFamily: Fonts.semiBold, fontSize: 13 },
  tarifaRow: { gap: 8 },
  tarifaChip: {
    paddingHorizontal: 14,
    paddingVertical: 10,
    borderRadius: Radii.md,
    borderWidth: 1,
    gap: 2,
  },
  tarifaName: { fontFamily: Fonts.bold, fontSize: 13 },
  tarifaMeta: { fontFamily: Fonts.semiBold, fontSize: 11, ...Typography.tabular },
  faceTabsRow: {
    flexDirection: 'row',
    gap: SpacingScale.sm,
  },
  faceTab: {
    flex: 1,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    gap: 6,
    paddingVertical: 10,
    borderRadius: Radii.md,
    borderWidth: 1,
  },
  faceTabText: { fontFamily: Fonts.semiBold, fontSize: 14 },
  doubleFaceHint: {
    fontFamily: Fonts.semiBold,
    fontSize: 12,
    textAlign: 'center',
  },
  metricsCard: { gap: 8 },
  metricsTop: { flexDirection: 'row', flexWrap: 'wrap' },
  metricsRow: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    gap: 8,
  },
  metricItem: { fontFamily: Fonts.regular, fontSize: 12, ...Typography.tabular },
  gestureHint: { fontFamily: Fonts.regular, fontSize: 11, lineHeight: 16 },
  toolsCard: { gap: SpacingScale.md },
  toolBtnsGrid: {
    flexDirection: 'row',
    flexWrap: 'wrap',
    gap: 8,
  },
  toolBtn: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 5,
    paddingHorizontal: 12,
    paddingVertical: 9,
    borderRadius: Radii.md,
    borderWidth: 1,
  },
  toolBtnText: { fontFamily: Fonts.semiBold, fontSize: 12 },
  footerBar: {
    padding: SpacingScale.lg,
    borderTopWidth: 1,
  },
});
