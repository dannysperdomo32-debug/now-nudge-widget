# Now Nudge Widget (Android)

Aplicación y widgets Android inspirados en **Now Nudge de Samsung (One UI / Galaxy AI)**, en español y con procesamiento **100% local** (sin permiso `android.permission.INTERNET`).

## APK compilado
- `/home/antigravity/NowNudge.apk` (`com.antigravity.nownudge`, `v1.0.0`, `minSdk 26`, `targetSdk 35`)

## Funciones principales
- **Widget Tarjeta `4×2` redimensionable**: sugerencia activa, navegación `<` `>`, escaneo de portapapeles y 3 chips de datos personales (`Nombre`, `Teléfono`, `Correo`).
- **Widget Píldora `4×1` compacta**: barra estilo One UI con acción rápida o escaneo.
- **Motor contextual local** (`NudgeAnalyzer.kt`): fechas/horas (Calendario), direcciones (Maps), teléfonos (Llamar/WhatsApp), correos, enlaces, códigos OTP/guías y detección de solicitudes de datos personales.
- **Activación sin permisos extra**: menú de texto seleccionado (`PROCESS_TEXT`), compartir (`SEND`), escaneo de portapapeles y mosaico en Ajustes rápidos.
- **Opcionales**: detección automática de notificaciones de mensajería (`NotificationListenerService`) y píldora flotante arrastrable (`SYSTEM_ALERT_WINDOW`).

## Compilar nuevamente
```bash
cd /home/antigravity/NowNudgeWidget
gradle assembleRelease --no-daemon
cp app/build/outputs/apk/release/app-release.apk /home/antigravity/NowNudge.apk
```
