# AGENTS.md — Control de Celular por Voz

Reglas para cualquier agente (opencode, Codex) que trabaje en esta carpeta. Se lee al
empezar cada sesión. Documentación e interacción en español.

## Qué es este proyecto

Réplica **clean-room** en UNA sola app Android de dos apps de referencia:

- Google Voice Access 17.1.987741882 — control del teléfono por voz (accesibilidad).
- FM App Studio Voice Command 1.3.2 — asistente, comandos, traductor y dictáfono.

Las funciones premium del original son gratis en la réplica. Se lee el artefacto para
entender qué hace y cómo; **no** se copian código, recursos, textos ni modelos.

App: `ar.com.controlvoz`, "Control por voz", Java + Gradle, sin servidor ni base de datos.

## Dónde está la verdad

| Archivo | Contenido |
|---|---|
| `replica/ambas-apps.md` | Funcionamiento y funciones reales de las dos apps, con evidencia de los APK. **Manda sobre `recon.md`.** |
| `replica/recon.md` | Mapa de producto. Sus conteos viejos (">1000 comandos", 220 features, 50 pantallas) están corregidos en `ambas-apps.md`. |
| `replica/features.csv` | Matriz de features (14 filas). |
| `replica/cobertura-voice-access.md` | Qué cubre la réplica frente a Voice Access. |
| `replica/build-log.md` | Bitácora compartida. Cada entrada firmada por su agente. |
| `MEMORY.md` | Estado del proyecto. Es lo único que ven los dos agentes; open-context solo lo ve opencode. |

## Estado actual (2026-12-12)

- En el S20 Ultra (`SM-G988B`) está instalada la app 0.1 construida por Codex: instalada
  17:23, actualizada 19:32. Hay dos rutas adb al mismo teléfono; usar siempre
  `-s R5CN606EP9T`.
- Implementado: escucha continua en servicio en primer plano con captura propia de audio
  (API 33, Android 13+) y modo compatible; alias de apps (Waze = "weiss"); abrir apps; tocar y
  mantener por etiquetas con desambiguación; desplazamiento; gestos; volumen y teclas
  multimedia; dictado y edición básica; overlay de etiquetas; temporizador; reintento.
- Probado por escrito en el teléfono: volumen multimedia (15→14→15) y "pausa" entregada a
  la sesión de YouTube. **Sin probar de punta a punta: órdenes habladas, etiquetas en
  Waze y gestos.**
- El SHA del APK instalado no coincide con `replica/app/build/outputs/apk/debug/app-debug.apk`:
  el build de Android no es reproducible. Eso **no** prueba que el código difiera.
- Voice Access de Google está instalado y compite por el micrófono.
- Réplica con `minSdk 26`; las dos originales exigen 32. La paridad se mide sobre una
  versión concreta de Android.

## Construir, instalar, verificar

```bash
cd replica && gradle assembleDebug          # Gradle 8.13 del sistema, Java 21, sin wrapper
adb -s R5CN606EP9T install -r app/build/outputs/apk/debug/app-debug.apk
adb -s R5CN606EP9T logcat -s ControlVoz     # etiqueta de log de la app
adb -s R5CN606EP9T shell dumpsys package ar.com.controlvoz | grep -E 'versionName|lastUpdateTime'
```

Después de instalar, anotar en la bitácora versión, `lastUpdateTime` y qué se verificó.

## Publicar una versión (obligatorio en cada build que se pruebe)

Repo privado (bajar el APK requiere iniciar sesión en GitHub): `cotagaita1460-art/control-por-voz`. Cada versión deja tres cosas:

1. **Entrada en `VERSIONES.md`** (`## vX.Y`): qué se hizo, problemas detectados, cómo se
   resolvieron y qué quedó probado y sin probar. Se escribe **antes** de publicar.
2. **APK archivado** en `apk/control-por-voz-X.Y.apk` (el anterior no se borra ni se
   pisa: por eso cada uno lleva su número).
3. **Release en GitHub** con el APK, más un commit y una etiqueta `vX.Y`.

Todo eso lo hace un solo comando:

```bash
scripts/release.sh 0.2
```

El script compila (subiendo `versionCode` y `versionName` si hace falta), archiva el APK,
commitea, etiqueta, sube el repo y crea la release. El APK se baja siempre del mismo
enlace, que apunta a la última versión:

<https://github.com/cotagaita1460-art/control-por-voz/releases/latest/download/control-por-voz.apk>

No se republica un número de versión: `release.sh` se niega. Si un APK falla en el
teléfono, se publica la versión siguiente con el arreglo y se anota el fallo en la
entrada correspondiente.

## Protocolo de trabajo conjunto (obligatorio)

1. **Antes de tocar nada**: leer este archivo, `git status` y las últimas 3 entradas de
   `replica/build-log.md`.
2. **Una tarea, un dueño**. Antes de empezar, añadir al final de `replica/build-log.md`:
   `EN CURSO — <opencode|codex> — <tarea> — <fecha hora>`.
3. **Un solo agente instala en el S20 a la vez**. Si hay un `EN CURSO` ajeno sin cerrar,
   no instalar ni reescribir sus archivos: preguntar.
4. **Al terminar**: entrada en la bitácora con la evidencia (comando, salida, pantalla o
   logcat) y commit firmado: `opencode: ...` o `codex: ...`. Cambios y commits pequeños.
5. **"Probado" solo con evidencia** en la bitácora o el logcat. Si no, escribir
   "pendiente de prueba".
6. **No reescribir trabajo ajeno**: si algo parece mal, anotarlo en la entrada y preguntar.
7. **No commitear**: `replica/analysis/` (1,1 GB), los `.apks`, las carpetas extraídas de
   APK ni `build/`. Están en `.gitignore`.
8. Lo que opencode guarde en open-context debe quedar resumido en `MEMORY.md` o en la
   bitácora: **Codex no lee open-context**.

## Reparto sugerido (el usuario puede cambiarlo)

- **codex**: implementación Android — código, build, instalación, pruebas en el teléfono.
- **opencode**: análisis de los originales, documentación, verificación independiente y
  auditoría del código.

El candado real es la entrada `EN CURSO` más `git`, no la propiedad exclusiva de archivos.

## Reglas de producto

- Selección por etiquetas y navegación por voz. El usuario autorizó números para
  desambiguar coincidencias y una cuadrícula opcional que solo se muestra a pedido.
- Reconocimiento con el motor de Google del sistema; nada de Vosk ni ASR propio.
- Todo gratis: sin anuncios, sin compras, sin cuotas, sin cuentas.
