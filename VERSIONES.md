# Versiones

Cada versión publicada tiene su sección aquí, su APK en `apk/` y una release en
GitHub. El APK que instala el teléfono sale siempre del mismo enlace:

**Descargar la última versión:**
https://github.com/cotagaita1460-art/control-por-voz/releases/latest/download/control-por-voz.apk

| versión | fecha | APK en el repo | estado |
|---|---|---|---|
| v0.1 | 2026-12-12 | `apk/control-por-voz-0.1.apk` | instalada en el S20; voz de punta a punta sin probar |

## v0.1 — 2026-12-12

**Versión:** 0.1 (versionCode 1). Es el APK que está instalado en el S20 Ultra,
extraído del teléfono (sha256 `7d39fe1c…ccae85d`).

**Qué se hizo:** primera versión funcional, construida por Codex.
- Escucha continua en un servicio en primer plano, con captura propia de audio
  (Android 14+) y modo compatible.
- Abrir apps por nombre con alias (Waze = "weiss").
- Tocar y mantener por etiquetas, con desambiguación cuando hay varias.
- Desplazamiento, gestos y navegación global (atrás, inicio, recientes, notificaciones).
- Volumen multimedia y teclas de reproducción.
- Dictado y edición básica de texto.
- Overlay de etiquetas, temporizador y reintento a los 7 s al cambiar de app.

**Problemas detectados y solución:**
- Se probó Vosk local y sonaba un pitido al reiniciar el reconocedor: se volvió al
  reconocedor de Google del sistema, con captura de audio propia para evitar el pitido.
- Los errores de red hacían caer la app a modo compatible: ahora usa el idioma del
  dispositivo y, si falla seguido, se detiene y avisa en vez de reiniciar en bucle.
- Resultados vacíos o de solo puntuación generaban "No pude ejecutar:" repetidos: se filtran.

**Probado en el teléfono:** volumen multimedia bajó y subió (15→14→15); la orden
"pausa" fue entregada por Android a la sesión de YouTube (no había video sonando).

**Sin probar:** reconocimiento hablado de extremo a extremo, etiquetas en Waze, gestos
y pulsación larga.

**Para probar:** Voice Access de Google también está activo y pelea por el micrófono;
conviene desactivarlo mientras se prueba esta app.
