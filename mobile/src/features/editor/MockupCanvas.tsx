import { Image } from 'expo-image';
import { ImagePlus } from 'lucide-react-native';
import { useEffect } from 'react';
import { Pressable, StyleSheet, Text, View } from 'react-native';
import { Gesture, GestureDetector } from 'react-native-gesture-handler';
import Animated, { useAnimatedStyle, useSharedValue } from 'react-native-reanimated';

import {
  limitarPosicionEnZona,
  normalizarAngulo,
  type MockupConfig,
  type MockupKey,
  type ZonaPx,
} from '@/features/editor/math/editorEscalas';
import { useAppTheme } from '@/theme/ThemeProvider';
import { Fonts, Radii } from '@/theme/tokens';

const MOCKUP_ASSETS: Record<MockupKey, number> = {
  TAZA: require('@/assets/mz/mockups/mug_isolated_on_background.jpg'),
  REMERA_FRENTE: require('@/assets/mz/mockups/remera.jpg'),
  REMERA_ESPALDA: require('@/assets/mz/mockups/remera_espalda.jpg'),
};

export interface MockupCanvasProps {
  canvasSize: number;
  mockupConfig: MockupConfig;
  zonaPx: ZonaPx;
  designUri: string | null;
  scaledW: number;
  scaledH: number;
  centerX: number;
  centerY: number;
  angleDeg: number;
  onTransformEnd: (next: { centerX: number; centerY: number; angleDeg: number }) => void;
  onPickImagePress: () => void;
}

export function MockupCanvas({
  canvasSize,
  mockupConfig,
  zonaPx,
  designUri,
  scaledW,
  scaledH,
  centerX,
  centerY,
  angleDeg,
  onTransformEnd,
  onPickImagePress,
}: MockupCanvasProps) {
  const { palette } = useAppTheme();

  const posX = useSharedValue(centerX);
  const posY = useSharedValue(centerY);
  const rotation = useSharedValue(angleDeg);
  const startX = useSharedValue(centerX);
  const startY = useSharedValue(centerY);
  const startAngle = useSharedValue(angleDeg);

  useEffect(() => {
    posX.value = centerX;
    posY.value = centerY;
    rotation.value = angleDeg;
  }, [centerX, centerY, angleDeg, posX, posY, rotation]);

  const panGesture = Gesture.Pan()
    .runOnJS(true)
    .onBegin(() => {
      startX.value = posX.value;
      startY.value = posY.value;
    })
    .onUpdate((event) => {
      const clamped = limitarPosicionEnZona(
        startX.value + event.translationX,
        startY.value + event.translationY,
        scaledW,
        scaledH,
        rotation.value,
        zonaPx
      );
      posX.value = clamped.left;
      posY.value = clamped.top;
    })
    .onEnd(() => {
      onTransformEnd({
        centerX: posX.value,
        centerY: posY.value,
        angleDeg: normalizarAngulo(rotation.value),
      });
    });

  const rotationGesture = Gesture.Rotation()
    .runOnJS(true)
    .onBegin(() => {
      startAngle.value = rotation.value;
    })
    .onUpdate((event) => {
      const deltaDeg = (event.rotation * 180) / Math.PI;
      const nextAngle = normalizarAngulo(startAngle.value + deltaDeg);
      const clamped = limitarPosicionEnZona(
        posX.value,
        posY.value,
        scaledW,
        scaledH,
        nextAngle,
        zonaPx
      );
      rotation.value = nextAngle;
      posX.value = clamped.left;
      posY.value = clamped.top;
    })
    .onEnd(() => {
      onTransformEnd({
        centerX: posX.value,
        centerY: posY.value,
        angleDeg: normalizarAngulo(rotation.value),
      });
    });

  const composedGesture = Gesture.Simultaneous(panGesture, rotationGesture);

  const animatedStampStyle = useAnimatedStyle(() => ({
    transform: [
      { translateX: posX.value - scaledW / 2 },
      { translateY: posY.value - scaledH / 2 },
      { rotate: `${rotation.value}deg` },
    ],
  }));

  return (
    <View
      style={[
        styles.stage,
        {
          width: canvasSize,
          height: canvasSize,
          backgroundColor: '#FFFFFF',
          borderColor: palette.border,
        },
      ]}>
      <Image
        source={MOCKUP_ASSETS[mockupConfig.key]}
        style={{ width: canvasSize, height: canvasSize }}
        contentFit="contain"
      />

      {/* Zona imprimible acotada */}
      <View
        pointerEvents={designUri ? 'none' : 'box-none'}
        style={[
          styles.printZone,
          {
            left: zonaPx.left,
            top: zonaPx.top,
            width: zonaPx.width,
            height: zonaPx.height,
            borderColor: palette.primary,
          },
        ]}>
        {!designUri ? (
          <Pressable
            onPress={onPickImagePress}
            style={[styles.emptyZoneCta, { backgroundColor: 'rgba(255,255,255,0.88)' }]}>
            <ImagePlus size={24} color={palette.primary} />
            <Text style={[styles.emptyZoneTitle, { color: palette.primary }]}>Subir diseño</Text>
            <Text style={styles.emptyZoneSub}>
              {mockupConfig.cmAncho} × {mockupConfig.cmAlto} cm
            </Text>
          </Pressable>
        ) : null}
      </View>

      {/* Estampa interactiva (arrastre acotado + rotación libre, escala bloqueada por tarifa) */}
      {designUri && scaledW > 0 && scaledH > 0 ? (
        <GestureDetector gesture={composedGesture}>
          <Animated.View
            style={[
              styles.stampBox,
              {
                width: scaledW,
                height: scaledH,
                borderColor: palette.primary,
              },
              animatedStampStyle,
            ]}>
            <Image
              source={{ uri: designUri }}
              style={styles.stampImage}
              contentFit="contain"
            />
          </Animated.View>
        </GestureDetector>
      ) : null}
    </View>
  );
}

const styles = StyleSheet.create({
  stage: {
    alignSelf: 'center',
    borderRadius: Radii.card,
    borderWidth: 1,
    overflow: 'hidden',
    position: 'relative',
  },
  printZone: {
    position: 'absolute',
    borderWidth: 1.5,
    borderStyle: 'dashed',
    borderRadius: 6,
    alignItems: 'center',
    justifyContent: 'center',
  },
  emptyZoneCta: {
    alignItems: 'center',
    justifyContent: 'center',
    paddingHorizontal: 14,
    paddingVertical: 12,
    borderRadius: Radii.md,
    gap: 4,
  },
  emptyZoneTitle: {
    fontFamily: Fonts.bold,
    fontSize: 13,
  },
  emptyZoneSub: {
    fontFamily: Fonts.semiBold,
    fontSize: 11,
    color: '#475569',
  },
  stampBox: {
    position: 'absolute',
    left: 0,
    top: 0,
    borderWidth: 1.5,
    borderRadius: 2,
  },
  stampImage: {
    width: '100%',
    height: '100%',
  },
});
