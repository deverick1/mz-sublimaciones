# MZ Sublimaciones — App Móvil

Aplicación móvil oficial de **MZ Sublimaciones** construida con **React Native**, **Expo** y **Expo Router**, conectada al backend de la plataforma para comprar, personalizar productos y seguir pedidos desde el celular (iOS y Android).

---

## Funcionalidades Incluidas

- **Inicio y Catálogo:** Exploración de productos por línea (*Personalizar*, *Básicos*, *Tazas* y *Diseño Listo*), detalle de producto, selección de talle/color/técnica y precios minoristas/mayoristas.
- **Editor Visual Móvil:** Carga de imágenes desde la galería del dispositivo, posicionamiento, escalado proporcional y rotación sobre la prenda o taza.
- **Carrito y Checkout:** Cotización sincronizada con el servidor, elección entre **Seña 50%** o **Total 100%**, transferencia bancaria y retorno automático desde **Mercado Pago** mediante deep link (`mzsublimaciones://`).
- **Perfil y Seguridad:** Inicio de sesión, registro, almacenamiento seguro de credenciales, seguimiento de *Mis Pedidos*, notificaciones y acceso a *Mis Descargas* para packs digitales.

---

## Requisitos Previos

- **Node.js 20+** y **npm**
- Backend de MZ Sublimaciones corriendo en tu red local o expuesto por HTTPS (ver [`docs/guides/GUIA-DESARROLLO-LOCAL.md`](../docs/guides/GUIA-DESARROLLO-LOCAL.md))
- **Expo Go** en un celular físico (misma red Wi-Fi) o emulador Android / simulador iOS

---

## Puesta en Marcha Local

### 1. Instalar dependencias
```powershell
cd mobile
npm install
```

### 2. Configurar la URL del backend
Copiá `.env.example` a `.env.local` y configurá la dirección de tu servidor:

```powershell
# Windows (PowerShell)
Copy-Item .env.example .env.local
```

```env
# IMPORTANTE: nunca uses "localhost" si probás en un celular físico.
# Usá la IP LAN de tu PC (misma red Wi-Fi) o la URL HTTPS del túnel Cloudflare.
EXPO_PUBLIC_API_BASE_URL=http://192.168.1.20:8080
```

> El archivo `.env.local` está ignorado en Git.

### 3. Iniciar Expo
```powershell
npm start
```

También podés abrir directamente una plataforma específica:
- `npm run android` — abrir en Android
- `npm run ios` — abrir en iOS
- `npm run web` — abrir vista web de Expo

---

## Pruebas y Calidad de Código

```powershell
# Ejecutar suite de tests unitarios (Jest)
npm test

# Modo watch durante desarrollo
npm run test:watch

# Verificación de tipos TypeScript
npm run typecheck

# Linter Expo
npm run lint
```

---

## Estructura de `src/`

```text
mobile/src/
├── app/         # Pantallas y rutas (Expo Router: tabs, auth, producto, editor, checkout, pago-retorno)
├── api/         # Cliente HTTP, endpoints y tipos de contrato con el backend
├── components/  # Componentes de interfaz reutilizables
├── config/      # Normalización y configuración de entorno (EXPO_PUBLIC_API_BASE_URL)
├── features/    # Lógica y secciones por módulo (catálogo, editor, checkout, perfil)
├── stores/      # Estado global de sesión y carrito (Zustand)
├── theme/       # Tokens visuales y soporte claro/oscuro
└── __tests__/   # Pruebas automatizadas con Jest
```
