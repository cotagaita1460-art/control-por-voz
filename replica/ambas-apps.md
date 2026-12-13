# Las dos apps de referencia: cómo funcionan y qué hacen

Fecha: 2026-12-12. Este documento reemplaza, para el análisis funcional, lo que
`recon.md` decía de oídas o deducía de la documentación pública. Todo lo que hay
aquí sale del artefacto instalable o de las cadenas de texto del propio APK.

Uso previsto: clean-room. Se lee para entender qué hace la app y cómo lo hace; no se
copian código, recursos, textos ni modelos del original.

## Artefactos verificados

| app | paquete | versión | minSdk / target | base.apk | SHA-256 base.apk |
|---|---|---|---|---|---|
| Google Voice Access | `com.google.android.apps.accessibility.voiceaccess` | 17.1.987741882 (138424) | 32 / 37 | 12.337.074 B | `8a6ff3dc…b15022c16401b6d5` |
| FM Voice Command | `com.fmappstudio.voicecommand` | 1.3.2 (10) | 32 / 36 | 35.168.159 B | `ef1e9a8b…5a586a5903dfeb7416` |

Splits analizados:

- Voice Access: `base` + `arm64-v8a` + módulo `icon_native` (2 modelos TFLite de 76 iconos, 6,3/6,4 MB) + módulo `deepclu` (`assets/model.zip`, 4,7 MB, y `libdeepclu_jni.so`). Nativo propio: `libva.so` (20,2 MB).
- FM: `base` + `arm64-v8a` (ML Kit OCR `libmlkit_google_ocr_pipeline.so` 11 MB, traducción `libtranslate_jni.so` 16 MB, TFLite 4,3 MB) + `xxhdpi`.

Herramientas: apktool (recursos y manifiestos), jadx (código Java recuperado; gran parte está ofuscado en `defpackage`), apkanalyzer (versiones), `unzip -l` (contenido de los splits). No hubo ejecución en dispositivo ni captura de tráfico.

---

# 1. Google Voice Access 17.1.987741882

## Cómo funciona

1. **Servicio de accesibilidad** `JustSpeakService`. Declara `typeAllMask`, IDs de vista, filtrado de teclas, ventanas interactivas, botón de accesibilidad, magnificación, gestos, captura de pantalla e `isAccessibilityTool="true"`.
2. **Captura de audio propia**: `AudioRecord` en modo `VOICE_RECOGNITION`, 16 kHz, mono, PCM 16 bits. Un `ContentProvider` no exportado (`…speech.recognitionservice.audio.impl.AudioRecordAudioProvider`) entrega el descriptor al reconocedor.
3. **Reconocimiento**: `SpeechRecognizer` del sistema con proveedor de Google, preferencia sin conexión, resultados parciales y eventos SODA (modelos de idioma descargables). La app afirma que la voz se reconoce **en el dispositivo** y que las transcripciones no se envían a Google.
4. **Interpretación**: analizador de comandos (gramática de frases empaquetada + modelo `deepclu` para lenguaje libre) y desambiguación ("¿Cuál?") cuando hay varias coincidencias.
5. **Ejecución**: acciones sobre nodos accesibles (clic, clic largo, texto, scroll, casillas, sliders) y gestos por coordenadas (toque, arrastre, deslizamiento, pellizco) dentro de una cuadrícula de selección. También acciones globales del sistema.
6. **Retorno al usuario**: barra de respuesta con la frase escuchada y el resultado, más overlays de números, etiquetas y cuadrícula. Chips de iconos (usuario, media, teléfono, clima…) sustituyen palabras por etiquetas accionables.
7. **Auxiliares**: aprendizaje federado (`brella`, servicios `VAExampleStore*`) y flags de Phenotype. No se encontraron endpoints de producto verificables en el barrido de rutas; solo rutas internas (`/phenotype/shared/`, ICU, perfetto).

## Qué hace (comandos textuales tomados de `values-es/strings.xml`)

| Área | Comandos / funciones |
|---|---|
| Abrir apps | `abre <app>`, `abrir <app> de trabajo`, `abrir aplicaciones` (cajón de apps), error explícito si hay homónimos |
| Navegación global | `atrás`, `ve al inicio`, `ver las aplicaciones recientes`, `ver las notificaciones`, `ajustes rápidos`, `aplicación anterior`, `apaga el dispositivo` (menú de apagado), `bloquear pantalla`, `hacer una captura de pantalla` |
| Etiquetas y números | `mostrar etiquetas`, `ocultar etiquetas`, `pon los números`, `oculta los números`, `ver las opciones para <N>`, `qué es el <N>`, `¿qué puedo decir?`, `mostrar todos los comandos`, descripción técnica traducida (`START_STATE_SEARCH_FIELD` → Buscar) |
| Cuadrícula | `mostrar cuadrícula`, `ocultar cuadrícula`, `más cuadrados`, `menos cuadrados`, tocar/mantener/deslizar/arrastrar/pellizcar por cuadrado; arrastrar **de** un cuadrado **a** otro |
| Gestos | `tocar/dale/pulsa <etiqueta>`, `mantén pulsado <etiqueta>`, `haz clic en <etiqueta>`, `deslizar desde borde superior/inferior/izquierdo/derecho`, `mostrar cuadrícula` para gestos arbitrarios |
| Desplazamiento | `desplaza [<X>] hacia arriba/abajo`, `desplaza el <X> a la izquierda/derecha`, `desplaza el <X> hasta el final/principio` |
| Dictado | `iniciar edición`, `escribe <texto>`, dictado libre en el cursor, `parar edición`; contraseñas solo si se muestran (`mostrar la contraseña`) |
| Edición de texto | `selecciona todo el texto`, `deselecciona el texto`, `borra todo el texto`, `borra el texto seleccionado`, `borra <palabra/frase>`, `borra desde/hasta`, `borra entre X y Y`, `borra las N palabras siguientes/anteriores` (también caracteres, líneas, párrafos y frases), `deshaz`, `rehaz`, `copia`, `corta`, `pega`, `pon el cursor antes/después/entre`, `avanza/retrocede N palabras`, `ve al principio/final del texto`, `selecciona desde X hasta Y`, `selecciona las N palabras siguientes`, `reemplaza X por Y`, `sustituye el texto entre X e Y`, `mayúscula <x>`, `minúscula <x>`, `<x> en mayúsculas`, `editar como email`, `muestra/esconde el teclado` |
| Puntuación dictada | coma, punto, dos puntos, punto y coma, comillas dobles/simples, exclamación, interrogación, nueva línea |
| Controles | `marca/desmarca la casilla <X>`, `aumentar/reducir <X>` (sliders etiquetados) |
| Dispositivo | `pon/quita el wifi`, `pon/quita el bluetooth`, `sube/baja el volumen`, `pon el volumen en silencio`, `quita el modo silencio`, `subir/bajar/silenciar/activar volumen del timbre` |
| Teléfono | `llamar a <contacto o número>` (con desambiguación y aviso de permiso), `responder llamada`, `copiar este número de teléfono` |
| Ampliación | `empezar a usar el zoom`, `ampliar`, `reducir`, `dejar de reducir`, `mover a la izquierda/derecha/arriba/abajo` |
| Sistema y ayuda | `ajustes de Voice Access`, `abre el tutorial`, `enviar comentarios`, `de nuevo` (repetir), `cancelar`/`detener`, encadenado de comandos con etiquetas alfabéticas para PIN (`alfa bravo`), `hola agente` / `Hey Google` para delegar al Asistente |

## Ajustes que expone

| Ajuste | Efecto |
|---|---|
| Verbos obligatorios | exige "tocar", "abrir", etc.; sin él acepta etiquetas sueltas |
| Tecla de activación | tecla o interruptor físico, comportamiento pulsar/mantener |
| Botón de activación (FAB) | botón flotante persistente para iniciar/pausar |
| Escucha al encender pantalla | escucha continua con pantalla encendida |
| Tiempo de espera sin voz | 30 s y se detiene |
| Activar en llamadas entrantes / activado durante llamadas | comportamiento en llamada |
| Reconocer iconos comunes | activa los modelos TFLite de 76 iconos |
| Tamaño de cuadrícula, contraste de etiquetas, mostrar bordes | apariencia del overlay |
| Selección de cuadrícula: activa, tamaño de objetivo, color | parámetros de la cuadrícula |
| Comandos: mostrar todos / categorías | catálogo en pantalla (Básico, Gestos, Etiquetas, Ampliación, Cuadrícula, Edición de texto) |
| Ayuda, tutorial, comentarios, privacidad | soporte |

## Idiomas y requisitos

- Reconocimiento en 7 idiomas: alemán, español, francés, inglés, italiano, japonés y portugués. El modelo de idioma (SODA) se descarga; sin descarga la app queda inutilizable y muestra un asistente de descarga.
- Depende de la app de Google / servicios de reconocimiento del sistema y de Android 12L o superior (minSdk 32).
- No tiene anuncios, compras ni cuentas.

## Límites observados

- Los iconos se reconocen solo entre 76 clases y solo si el ajuste está activo.
- El aprendizaje federado implica enviar ejemplos de uso; en la réplica no se replica.
- No hay OCR de texto general ni lectura de pantalla más allá del árbol de accesibilidad y de la captura para iconos.

---

# 2. FM App Studio Voice Command 1.3.2

## Cómo funciona

1. **Una sola Activity** (`ui.MainActivity`) con navegación Compose: **46 destinos** declarados por las clases `*NavKey` (Splash, StartNow, Onboarding, Home, More, Assistant, VoiceAssist, ControlByVoice, ControlPhone, CommandGrid, CommandMaps, Commands, CommandCategory, CommandList, GroupCommands, HowToUse, Help, History, ChatHistory, CommandHistory, Language, VoiceLanguage, Settings, AssistantSettings, SkillSettings, Devices, DeviceHub, DeviceGrid, DeviceDetail, Setup, AddDevice, SelectDevice, GroupGuide, Premium, UuDai, RecordVoice, Translator, VoiceTranslator, Camera, TranslateImage, ChooseLanguage, TranslationHistory, TranslationDetail, Login, Checklist, Retention).
2. **Palabra de activación**: `WakeService` en primer plano con `AudioRecord` y OpenWakeWord (TFLite: `hey_jarvis_v0.1.tflite`, `melspectrogram.tflite`, `embedding_model.tflite`). Al detectar "Hey Jarvis" abre la pantalla de escucha, incluso sobre otras apps. `BootBroadcastReceiver` lo relanza tras reiniciar.
3. **Reconocimiento de voz**: `SpeechRecognizer` / `RecognizerIntent` del sistema (no trae ASR propio). Descarga el paquete de idioma si falta. Salida por TTS de Android, snackbar o toast, configurable.
4. **Asistente**: un enrutador de intenciones reparte la frase entre **13 skills**: calculadora, chiste, letras de canciones, control multimedia, navegación, abrir apps, búsqueda, teléfono, hora actual, temporizador, traducir, control de escucha y tiempo (clima). Cada skill tiene ajustes propios (ciudad y unidades para clima, permisos para teléfono).
5. **Control por voz**: catálogo de comandos de teléfono con categorías, favoritos y ejecución. Está limitado por cuota diaria gratuita y es el gancho del Premium.
6. **Comandos**: `assets/noi_dung/commands.json` con **25 grupos y 229 frases** listas para usar. Favoritos persistidos, lectura en voz alta y pantalla "¿Cómo se usa?".
7. **Traductor**: ML Kit Translate + ML Kit OCR + CameraX. Tres modos (texto, voz, cámara) y galería; idiomas con búsqueda, recientes e intercambio; historial y detalle con copiar y leer.
8. **Grabar voz (dictáfono)**: dictado continuo, historial y lectura en voz alta.
9. **Dispositivos**: hub de guías para Echo/Show, Ring, iRobot, Fire TV y hogar inteligente. Son **guías de frases y pasos**, no control real de esos aparatos.
10. **Persistencia**: Room con 4 tablas: `chat_history`, `command_session_messages`, `recorded_commands`, `translation_history`.
11. **Contexto del idioma**: `voice_command_contexts.json` (v1.0) con 15 idiomas, 27 intenciones, 13 temas, sinónimos, reglas de aclaración y fallbacks. `control_phone_voice_trending_prompts.json` aporta 20 prompts de tendencia con 17 intenciones (`OPEN_APP`, `OPEN_MAPS_SEARCH`, `SET_TIMER`, `ADJUST_VOLUME`, `TOGGLE_FLASHLIGHT`, `OPEN_WEATHER`, `SET_ALARM`, `INSERT_CALENDAR_EVENT`, `OPEN_MESSAGES_APP`, `SHOW_HOME_SCREEN`, `OPEN_MAPS_DIRECTIONS`, `OPEN_DIALER`…).
12. **Monetización**: Play Billing con productos `voicecommand.premium` y `saleoff-50`; cuota `free_uses_per_day` (2 usos); anuncios con AppLovin MAX, Pangle (ByteDance), Meta Audience Network, Mintegral/MBridge y mediación de Google Ads; atribución con Adjust; licencia con Play (`pairip`); telemetría APM.

## Qué hace

| Área | Funciones |
|---|---|
| Asistente | Chat voz/texto, 13 skills, respuestas TTS, historial con borrado, formulario de reporte |
| Control por voz | 12 categorías (básico, alarmas/hora, calendario, mapas, mensajes, música, navegación, abrir apps, teléfono/llamadas, ajustes, clima, favoritos), ejecución, cuota gratis visible ("Ejecuciones gratis restantes hoy: N") |
| Comandos | 25 grupos y 229 frases; categorías (Básico, Música, Spotify, Alarmas, Calendario, Local y tráfico, Bluetooth, Llamadas y mensajes, Mostrar, Notificaciones, Festivos, Hogar inteligente, EQ, Familia, Recetas, Donación, Compras, Navidad, Echo Show, Fire TV remoto, Comida, Desempate, Skills, Ring, iRobot); favoritos; TTS |
| Traductor IA | Texto, voz, cámara y galería; origen/destino con búsqueda y recientes; intercambiar; flash; historial y detalle; copiar y leer |
| Grabar voz | Dictado a texto, historial, borrar, leer en voz alta |
| Dispositivos | Buscar/añadir dispositivo, selección, guías agrupadas (Echo, Show, Ring, iRobot, Fire TV, Hogar inteligente, Skills, Skype, rutinas) |
| Historial | Pestañas Chat y Comandos, borrado total o por ítem |
| Ajustes | Entrada (micrófono, voz a texto externo, solo cuadro de texto); salida (TTS, snackbar, toast); sonido al escuchar (alarma, multimedia, notificación, ninguno); unidades de temperatura (C/F/K) y longitud (métrico/imperial); ciudad por defecto; idioma; palabra de activación; Premium; privacidad; calificar y compartir |
| Onboarding | 4 pasos, permisos de micrófono y notificaciones, activación de "Hey Jarvis" |
| Premium | Sin anuncios, Control por voz ilimitado y "cualquier idioma"; planes semanal, mensual, anual, de por vida y oferta temporal `saleoff-50` |

## Qué no hace

- No controla Echo, Ring, iRobot ni Fire TV de verdad: solo muestra guías y frases.
- No incluye ASR propio ni offline real: depende del reconocedor del sistema (el traductor sí es on-device con packs descargables).
- "Más de 1000 comandos" es texto de onboarding: el asset empaquetado tiene 229.
- El control del teléfono no usa accesibilidad; ejecuta intenciones de Android (abrir apps, llamar, alarmas, ajustes, mapas, multimedia), por eso no puede tocar controles de otras apps.
- Cuota gratuita de 2 usos diarios en Control por voz y Asistente; el resto de funciones queda tras anuncios o Premium.

---

# 3. Comparación y qué significa para la réplica

| Área | Voice Access | Voice Command | Estado en `replica/app` |
|---|---|---|---|
| Escucha continua | Sí, 7 idiomas, on-device, con auto-timeout | Solo palabra clave "Hey Jarvis" | Parcial: foreground service + reconocedor del sistema con audio propio |
| Abrir apps | Sí, con perfil de trabajo y homónimos | Sí (skill + control) | Parcial, probado por escrito |
| Tocar/etiquetas por nombre | Sí (texto, descripción, iconos) | No | Parcial (texto/descripción/pista) |
| Números y cuadrícula | Sí, con gestos por cuadrado | No | Excluido por decisión del usuario |
| Dictado y edición | Muy completo (cursor, rangos, puntuación, reemplazo) | Solo dictáfono y traductor | Parcial (escribir, copiar/cortar/pegar, borrar todo) |
| Gestos | Toque, largo, arrastre, deslizamiento, pellizco, bordes | No | Parcial (deslizar 4 direcciones, scroll vertical) |
| Navegación global | Todas | No | Implementado y probado por escrito en parte |
| Volumen y multimedia | Volumen general y timbre | Control multimedia por skill | Implementado (volumen multimedia y teclas) |
| Llamadas | Llamar y responder | Skill teléfono | Pendiente |
| Traducción | No | Texto, voz, cámara | Pendiente (es la función estrella de FM) |
| Dictáfono | No | Sí, con historial y TTS | Pendiente |
| Clima, hora, calculadora, chistes, letras | No | Sí (skills) | Pendiente |
| Catálogo de comandos y favoritos | Sí (on-screen) | 229 frases + favoritos | Pendiente |
| Ayuda/tutorial | Sí | Sí | Parcial (ayuda en pantalla) |
| Anuncios / compras / cuota | No | Sí (5 redes + billing + 2/día) | No se replica: todo gratis |

## Correcciones a la documentación anterior

1. `recon.md` decía ">1000 comandos" en FM. Real: **229 frases en 25 grupos** (`assets/noi_dung/commands.json`) más 20 prompts de tendencia.
2. `recon.md` describía 50 pantallas como si fueran de las apps; en realidad es una fusión sintética. Voice Access tiene ~12 pantallas reales (ajustes, tutorial, comandos, asistente de configuración, overlays, barra de respuesta). FM tiene **46 destinos** de navegación reales.
3. `recon.md` atribuía 220 features a `features.csv`; el CSV actual tiene **14 filas**. Los conteos de la línea "Must: 100 / should: 67 / could: 28 / skip: 25" no corresponden a ningún archivo existente.
4. `build-log.md` menciona Vosk local; no hay Vosk en `app/libs` ni en el APK (45 KB). El motor real es el reconocedor del sistema.
5. La ficha de Voice Access basada solo en documentación se queda corta: el APK real confirma comandos que la guía resume (encadenado de PIN, casillas, sliders, copiar/cortar/pegar, copiar número, perfil de trabajo, "aplicación anterior", asistente "hola agente", iconos de 76 clases).
6. Ambas apps exigen `minSdk 32`; la réplica usa `minSdk 26`. Cualquier afirmación de paridad tiene que decir sobre qué Android se mide.

## Evidencia y confianza

| Dato | Fuente | Confianza |
|---|---|---|
| Paquete, versión y SHA-256 | apkanalyzer + sha256sum sobre `base.apk` | Alta |
| Permisos, servicios y flags de accesibilidad | `AndroidManifest.xml` y `res/xml/accessibilityservice.xml` | Alta |
| Comandos de VA | 1218 cadenas en `values-es/strings.xml` (108 `command_*`, 17 `volume_*`, 31 `select_*`, 18 `scroll_*`, 11 `swipe_*`, 36 `delete_*`, 34 `point_*`, 36 `smart_*`) | Alta para existencia; no probados uno a uno |
| Captura y reconocimiento de VA | `code0/sources` (jadx) + `informe.md` de esta carpeta | Media: código ofuscado, sin ejecución |
| Modelos de iconos y deepclu | contenido de los splits `.apk` | Alta |
| 229 frases y 25 grupos de FM | `assets/noi_dung/commands.json` | Alta |
| 46 destinos de FM | clases `*NavKey` en jadx | Alta |
| 13 skills de FM | `feature_assistant_skill_*` y `feature_settings_skill_*` en `values-es` | Alta |
| Cuota de 2 usos y productos | `free_uses_per_day`, `voicecommand.premium`, `saleoff-50` en smali | Alta |
| Redes de anuncios | manifiesto y librerías nativas de los splits | Alta |
| Que el catálogo de comandos "funcione" en cada pantalla | no ejecutado | Baja: requieren prueba real |

## Lo que no se pudo verificar

- Ninguna app se ejecutó: no hay prueba de que cada comando se interprete y ejecute, ni latencias, ni consumo.
- No se capturó tráfico: no consta qué se envía a Google (VA) ni a Adjust/redes (FM), más allá de lo que declara el manifiesto.
- No se probó el traductor ni el OCR de FM con imágenes reales.
- No se probó la palabra "Hey Jarvis" ni la sensibilidad del detector.
