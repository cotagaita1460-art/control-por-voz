# MEMORY — Control de Celular por Voz

## Objetivo

Réplica clean-room en UNA app Android (`ar.com.controlvoz`) de Google Voice Access 17.1
y FM App Studio Voice Command 1.3.2, con las funciones premium del original gratis. Sin
servidor, sin anuncios, sin cuentas.

Trabajo conjunto opencode + Codex: las reglas están en `AGENTS.md` (raíz del proyecto).

## Estado (2026-12-12)

- App 0.1 instalada en el S20 Ultra (serial `R5CN606EP9T`), construida por Codex.
  Instalada 17:23, actualizada 19:32.
- Implementado: escucha continua (servicio en primer plano, captura propia de audio
  API 34+ y modo compatible), alias de apps, abrir apps, tocar/mantener por etiquetas con
  desambiguación, desplazamiento, gestos, volumen y teclas multimedia, dictado y edición
  básica, overlay de etiquetas, temporizador, reintento.
- Verificado por escrito: volumen 15→14→15 y "pausa" entregada a YouTube.
- Sin probar de punta a punta: órdenes habladas, etiquetas en Waze, gestos.
- SHA del APK instalado ≠ APK local: el build no es reproducible; no prueba divergencia.

### v0.2 (sin publicar, implementada, **sin probar en teléfono**)

- Llamadas por voz: `CALL_PHONE` / `READ_CONTACTS` con caída a `ACTION_DIAL` cuando falta
  permiso.
- Edición de texto completa vía accesibilidad: seleccionar, copiar, cortar, pegar,
  borrar rangos, mover cursor, reemplazar.
- Asistente básico sin red: hora por TTS, temporizador con `AlarmManager` inexacto +
  cancelación, calculadora con parser propio.
- Catálogo "qué puedo decir" con salida por TTS.
- Correcciones en `scripts/release.sh`: release en draft hasta verificar asset,
  validación del APK archivado, staging explícito (sin `add -A` ni `tag -f`).

## Documentos

- `replica/ambas-apps.md` — funcionamiento y funciones reales de las dos apps (evidencia
  de los APK). Manda sobre `recon.md`.
- `replica/build-log.md` — bitácora compartida, entradas firmadas.
- `replica/recon.md`, `replica/features.csv`, `replica/cobertura-voice-access.md` — recon.
- `replica/app/src` — 6 clases Java + manifiesto + recursos (9 archivos).
- `VERSIONES.md` — qué se hizo, qué falló y qué se probó en cada versión.
- `AGENTS.md` — reglas de trabajo conjunto y publicación.

## Publicación

- Repo público: https://github.com/cotagaita1460-art/control-por-voz
- APK siempre en el mismo enlace (última versión):
  https://github.com/cotagaita1460-art/control-por-voz/releases/latest/download/control-por-voz.apk
- Cada versión: entrada en `VERSIONES.md`, APK en `apk/control-por-voz-X.Y.apk`, commit,
  etiqueta `vX.Y` y release. Lo hace `scripts/release.sh X.Y` (se niega a republicar un
  número ya usado).
- v0.1 publicada (2026-12-12) con el APK extraído del S20 (sha256 `7d39fe1c…`).

## Correcciones al recon viejo (verificadas en los artefactos)

- FM: 25 grupos y **229 frases** en `commands.json` (no ">1000": eso es marketing).
- FM: **46 destinos** de navegación reales; VA ~12 pantallas reales (no 50 fusionadas).
- `features.csv` tiene **14 filas** (no 220).
- No hay Vosk: el motor es el reconocedor del sistema.
- Ambas originales exigen `minSdk 32`; la réplica usa 26.

## Pendientes funcionales (orden propuesto)

1. Verificar reconocimiento hablado de extremo a extremo.
2. Etiquetas y selección en Waze.
3. Gestos y pulsación larga.
4. Llamadas (llamar, responder, copiar número).
5. Traducción, dictáfono y skills de FM (clima, hora, temporizador, calculadora).
6. Palabra de activación (evaluar consumo).

## Riesgos

- Voice Access de Google compite por el micrófono.
- Accesibilidad y captura de audio son permisos sensibles; probar en dispositivo real.
- La memoria de open-context está en SQLite; el espejo JSON hay que regenerarlo antes de
  sincronizar (ver `scripts/` del repo de memoria).

## Traspaso Codex → OpenCode (2026-12-12)

- Resumen detallado y prioridades: `HANDOFF-CODEX-OPENCODE.md`. El estado confirmado y las pruebas se mantienen en `replica/build-log.md` y `replica/cobertura-voice-access.md`. El APK de etiquetas compilado al final de la sesión Codex no se instaló ni probó después del último cambio.
- OpenContext: burbuja `01M9NXFZJC8745RF7PVZ02VBC2`, traspaso `01M9PFGB1YXD98V74N6A6DMCA0` (incluye enlace a conversación compartida).
- OpenCode: sesión importada `ses_3251f3a569908e3fae5aaa3919` contiene resumen y enlace; confirmar selección del proyecto por directorio. La sesión original `ses_d942d9903ffeYAGBID0krnY2DN` sigue intacta.

## v0.4 — control multimedia (2026-12-12)

- Preparada e instalada: el control busca una sesión activa mediante acceso a notificaciones y le envía teclas directamente; no lee ni almacena notificaciones. Se añadió explicación del acceso en la app.
- S20: probados pausa, reproducir, siguiente y anterior contra una sesión de prueba; pausado → reproducción → pausa en Morphe Music mediante órdenes escritas. Reconocimiento hablado y otros reproductores pendientes. El micrófono está sin permiso.

## v0.5 — dictado (2026-12-13)

- Corregido el tratamiento del texto de sugerencia en campos vacíos. Instalada y probada en S20 con un campo Android de prueba y órdenes escritas: sugerencia → Paris; Paris → ParisParis. App temporal eliminada. Pendiente voz y prueba específica en música; micrófono sin permiso.

## v0.6 — opciones y silencio (2026-12-13)

- Números temporales para desambiguar etiquetas, autorizados por el usuario; selección por número y silencio multimedia. En S20, órdenes escritas seleccionaron la segunda de dos opciones y cambiaron mute false → true → false. TTS puede omitir la primera pregunta durante su inicialización; corregir en siguiente versión. Voz no probada.

## v0.7 — pregunta hablada (2026-12-13)

- TTS espera inicialización antes de preguntar por opciones; al elegir se cancela la pregunta. S20: log confirmó inicio de respuesta hablada y «la primera» activó el primer botón de una app temporal. En v0.6 se verificaron opción 2 y mute multimedia; pendiente voz y app de música. RECORD_AUDIO denegado y volumen multimedia en 0 durante prueba.

## v0.8 — Android 10 y etiquetas (2026-12-13)

- `minSdk 26`, lint sin errores. Escucha compatible no contabiliza silencio normal como error. Etiquetas se actualizan con eventos de pantalla y se ocultan explícitamente; v0.8 instalada en S20 Android 13 y verificada con órdenes escritas sobre app temporal. Comandos hablados pendientes; en Android 10–12 el reconocedor de Google puede emitir sonidos al reiniciarse.

## v0.10 — capturas, cuadrícula y edición (2026-12-13)

- Usuario autorizó cuadrícula opcional. Implementada y probada por escrito en S20 con zoom y toque, más inserción antes de una frase y puntuación. Capturas y Markdown analizados; la matriz `replica/cobertura-capturas.md` distingue funciones pendientes. Gestos restantes y voz requieren prueba.

Panel v0.11 con mascota configurable. Ver VERSIONES.md para las pruebas en S20.

v0.12: el toque inicia escucha sobre otras apps. Probados en S20 el arranque y la reacción visual a pausa de música.

v0.13: expresiones animadas sobre el retrato original, selector de prueba en Mi chanchito.
