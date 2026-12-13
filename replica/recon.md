# Recon map: Voice Access + Voice Command Fusion (Android)

Scope: Una única app Android que fusiona el motor de accesibilidad de Google Voice Access (números, etiquetas, cuadrícula, dictado avanzado, gestos) con el paquete asistente+comandos+traductor+dictáfono de "Voice Command: Voice Assistant" (FM App Studio). Todo gratuito, sin anuncios, sin billing.
For: Usuario final que quiere control total por voz en español, offline-first donde sea posible.
Date: 2026-12-12

## Sources

| # | source | URL | notes |
|---|--------|-----|-------|
| 1 | Google Voice Access — Inicio | https://support.google.com/accessibility/android/answer/6151848 | Documentación oficial |
| 2 | Google Voice Access — Comandos | https://support.google.com/accessibility/android/answer/6151854 | Lista completa de comandos |
| 3 | Google Voice Access — Configuración | https://support.google.com/accessibility/android/answer/6151843 | Ajustes de escucha, overlays, activación |
| 4 | Google Play Store — Voice Access | https://play.google.com/store/apps/details?id=com.google.android.apps.voiceaccess | Ficha de tienda, sin compras in-app |
| 5 | APK descompilada — Voice Command 1.3.2 | `replica/analysis/` (jadx) | Package: com.fmappstudio.voicecommand; 41 pantallas, 4 componentes manifest |
| 6 | assets/noi_dung/commands.json | `replica/analysis/assets/noi_dung/commands.json` | >1000 frases ready-made en ~20 grupos |
| 7 | assets/openWakeWord/*.tflite | `replica/analysis/assets/openWakeWord/` | Modelos "Hey Jarvis": embedding_model.tflite, hey_jarvis_v0.1.tflite, melspectrogram.tflite |
| 8 | Room schema (baseproject.db) | `replica/analysis/` (DAOs/entidades) | Historial traducciones/comandos, favoritos, registros con timestamp |
| 9 | DataStore/SharedPreferences keys | `replica/analysis/` (SettingsRepository) | Config, idioma, wake, cuota free_uses_per_day=2, flags premium |
| 10 | Uptodown fake APK | — | La APK que tenía el usuario era com.uptodown (tienda), NO Voice Access; se descarta |

## Core loop

El usuario activa la escucha (wake word "Hey Jarvis" / atajo accesibilidad / botón flotante), dice un comando, la app ejecuta la acción en el sistema (accesibilidad: toque/gestos/dictado; asistente: skill/respuesta; teléfono: llamar/abrir app; traductor: voz/cámara/texto) y vuelve a escuchar, todo sin salir de la app y sin cuotas ni anuncios.

## Screens

| ID | screen | route / how to reach | purpose | key components | states seen |
|---|---|---|---|---|---|
| S01 | Splash | Launcher | Inicialización, carga modelos ASR/TTS/wake | Progress, logo | loading, ready, error |
| S02 | Start Now | S01 → auto | Pantalla de bienvenida, botón principal | Button primary, ilustración | default |
| S03 | Onboarding (3 pasos) | S02 → "Empezar" | Permisos micrófono, accesibilidad, overlay, notificaciones | Stepper, PermissionCard, Button | step1/2/3, granted, denied |
| S04 | Home / Dashboard | S03 done / launcher | Centro de comando: micrófono grande, acceso rápido a áreas | MicButton, QuickActionGrid, StatusBar | listening, idle, processing, error |
| S05 | More / Overflow | S04 → FAB/menú | Entrada a áreas secundarias | NavigationDrawer, ListItem | expanded, collapsed |
| S06 | Voice Assistant (Chat) | S04 → "Asistente" / S05 | Chat por voz/texto con skills, historial, TTS | ChatList, MessageBubble, MicInput, SkillChip | empty, chatting, speaking, thinking |
| S07 | Control by Voice | S04 → "Controlar teléfono" / S05 | Catálogo de acciones de teléfono (apps, llamadas, SMS, música, mapas, alarmas, calendario, ajustes, clima) | CategoryGrid, CommandCard, SearchBar | loaded, filtering, executing |
| S08 | Voice Language | S04 → Settings → Idioma / S05 | Selector de idioma de reconocimiento y síntesis | LanguagePicker, DownloadButton, OfflineBadge | online, downloading, offline-ready |
| S09 | Wake Word Setup | S04 → Settings → Wake word / S05 | Activar/desactivar "Hey Jarvis", sensibilidad, prueba | Toggle, Slider, TestButton, ModelStatus | off, on, downloading, testing |
| S10 | Overlay Guide | S04 → Settings → Overlay / S05 | Guía visual del botón flotante y barra de comentarios | Carousel, Image, Stepper | step1-4 |
| S11 | Commands Catalog | S04 → "Comandos" / S05 | Buscador global de todos los comandos (VA + FM) | SearchBar, CommandList, GroupTabs | all, filtered, favorites |
| S12 | Command Groups | S11 → pestaña Grupos | Vista por grupos (básico, llamadas, mensajes, mapas, navegación, clima, alarmas, calendario, música, ajustes, abrir apps, smart home guía, Spotify, Echo, iRobot, Ring, Skype, rutinas, recetas, Navidad) | TabBar, GroupCard | expanded, collapsed |
| S13 | Command Category | S12 → grupo | Detalle de categoría con subcomandos | List, CommandDetail | loaded |
| S14 | Command List | S13 / S11 → búsqueda | Lista plana de frases con acción asociada | RecyclerView, CommandRow | loaded, executing |
| S15 | Control Phone (legacy FM) | S07 → sub-área | Pantalla específica de control de teléfono (apps, llamadas, mensajes, música, mapas, navegación, alarmas, calendario, ajustes, clima) | TabLayout, ViewPager, ControlCard | tab1-10 |
| S16 | Grid Commands (FM) | S07 → "Cuadrícula" | Comandos de cuadrícula tipo FM (diferente a VA grid) | GridView, GridCommandCard | loaded |
| S17 | Maps Commands | S07 → "Mapas" | Comandos específicos de Maps/navegación | MapPreview, CommandList | loaded |
| S18 | Device Hub (guía Alexa) | S05 → "Dispositivos" | Hub de guías para Echo/Show/iRobot/Ring/Skype (SOLO guía, no control real) | DeviceGrid, GuideCard | loaded |
| S19 | Device Grid | S18 → dispositivo | Grid de comandos de guía para ese dispositivo | GridView, GuideCommandCard | loaded |
| S20 | Select Device | S18 → "Añadir" | Selector de tipo de dispositivo para guía | RadioGroup, DeviceTypeCard | selecting, confirmed |
| S21 | Device Detail | S19 → comando | Detalle de guía: pasos, frases de voz, capturas | Stepper, VoicePhrase, Screenshot | step1-n |
| S22 | Group Guide | S12 → grupo "guía" | Vista agrupada de guías (Alexa, Echo Show, etc.) | ExpandableList, GuideGroup | expanded |
| S23 | Device Setup | S21 → "Configurar" | Pasos de configuración real del dispositivo externo (enlace a app del fabricante) | WebView, Button, Checklist | loading, linked |
| S24 | Chat History | S06 → "Historial" / S05 | Historial de conversaciones con asistente (borrado individual/global) | ChatHistoryList, DeleteAction, SearchBar | empty, loaded, deleting |
| S25 | Command History | S07 → "Historial" / S05 | Historial de comandos ejecutados (borrado individual/global) | CommandHistoryList, DeleteAction, FilterChips | empty, loaded, deleting |
| S26 | Record Voice (Dictáfono) | S04 → "Dictáfono" / S05 | Grabación voz→texto, historial, leer en voz alta | RecordButton, Waveform, TranscriptList, TTSButton | idle, recording, processing, playing |
| S27 | Settings | S04 → engranaje / S05 | Configuración global: idioma, skills, TTS, unidades, ciudad, wake, overlay, privacidad | SettingsSection, PreferenceRow, Toggle, Slider | loaded, saving |
| S28 | Assistant Settings | S27 → "Asistente" | Skills on/off, TTS voz/velocidad, historial chat | SkillToggle, TTSSelector, HistoryToggle | loaded |
| S29 | Skill Settings | S28 → skill | Configuración por skill (ej. clima: ciudad, unidades) | FormField, Picker, Toggle | loaded, saving |
| S30 | Language Settings | S27 → "Idioma" / S08 | Idioma ASR/TTS, paquetes offline, voz preferida | LanguagePicker, DownloadManager, VoicePicker | online, downloading, ready |
| S31 | Premium (FM) | — | **NO EXISTE EN LA RÉPLICA** (todo gratis) | — | skip |
| S32 | Premium Offer (FM) | — | **NO EXISTE EN LA RÉPLICA** (todo gratis) | — | skip |
| S33 | Translator | S04 → "Traductor" / S05 | Traductor 3 modos: texto, voz, cámara | ModeTabs, TranslatorView | text, voice, camera |
| S34 | Voice Translator | S33 → pestaña Voz | Traducción habla-habla con detección automática de idioma | DualMic, LanguageDetector, TTSOutput | listening, translating, speaking |
| S35 | Choose Language | S33 / S34 / S36 | Selector de idioma origen/destino con packs offline | LanguagePairPicker, DownloadButton | selecting, downloading |
| S36 | Camera Translator | S33 → pestaña Cámara | OCR con CameraX + ML Kit, overlay traducción | CameraPreview, OCROverlay, CaptureButton | preview, processing, result |
| S37 | Image Translation | S36 → resultado / galería | Traducción de imagen de galería | ImageView, TranslationOverlay, ShareAction | loaded, translating |
| S38 | Translation History | S33 → "Historial" / S05 | Historial de traducciones (texto/voz/cámara) con detalle | HistoryList, FilterTabs, DeleteAction | empty, loaded |
| S39 | Translation Detail | S38 → item | Detalle: texto original, traducido, audio, copiar, compartir | TextPair, TTSButton, CopyButton, ShareButton | loaded |
| S40 | Help / Tutorial | S04 → "Ayuda" / S05 | Tutorial interactivo 3 pasos + "¿Qué puedo decir?" + todos los comandos | Stepper, CommandSearch, VideoPlayer | step1-3, search |
| S41 | Retention (FM) | — | **SKIP** (oferta al desinstalar, no aplica) | — | skip |
| S42 | Accessibility Setup Wizard | S03 → paso accesibilidad | Asistente para activar AccessibilityService, conceder permisos, atajo | Stepper, SettingsDeepLink, TestOverlay | step1-4, granted, denied |
| S43 | Interactive Tutorial (VA) | S42 → "Tutorial" | Tutorial oficial Voice Access: números, etiquetas, cuadrícula, dictado | Stepper, OverlayDemo, PracticeArea | step1-8, completed |
| S44 | Feedback Bar Overlay | Siempre visible en escucha | Barra superior: muestra lo escuchado, respuestas, botón pausa | FeedbackBar, PauseButton, Transcript | listening, paused, error |
| S45 | Numbers Overlay | Comando "Mostrar números" | Números sobre todos los elementos interactivos | NumberOverlay, GridOverlay, SettingsGear | visible, hidden, auto-hide |
| S46 | Labels Overlay | Comando "Mostrar etiquetas" | Etiquetas con nombres de iconos (opción reconocer iconos comunes) | LabelOverlay, IconRecognizerToggle | visible, hidden, auto-hide |
| S47 | Grid Overlay (VA) | Comando "Mostrar cuadrícula" | Cuadrícula densa para tocar/arrastrar/deslizar/pellizcar por número | GridOverlay, DensitySlider, GestureHints | visible, hidden, density-1-20 |
| S48 | Activation Key Settings | S27 → "Tecla activación" | Configurar tecla física/Bluetooth: pulsar 1 vez / mantener pulsado | RadioGroup, KeyTest, ShortcutPicker | configured, testing |
| S49 | Voice Access Settings | S27 → "Acceso por voz" | Ajustes específicos VA: timeout 30s, cancelar al tocar, comportamiento encendido pantalla, llamadas, teclado al detenerse | Toggle, RadioGroup, Slider | loaded, saving |
| S50 | What Can I Say / All Commands | S40 → "Todos los comandos" | Lista completa unificada (VA + FM) con búsqueda y categorías | SearchBar, CategorizedList, FavoriteToggle | loaded, searching |

## Flows

```
F01 Instalación / Onboarding + Permisos
    S01 -> S02 -> S03 (mic, accessibility, overlay, notifications) -> S42 -> S43 -> S04
    happy path clicks: 8
    edge: permiso denegado → deep link a ajustes; accesibilidad off → S42 loop; modelo wake no descargado → descarga en S09
```

```
F02 Activar accesibilidad / atajo
    S04 -> S48 (tecla física) / S49 (ajustes VA) / S10 (overlay guide) -> atajo activo
    happy path clicks: 3-5
    edge: atajo ya ocupado → selector alternativo; Bluetooth no emparejado → guía emparejamiento
```

```
F03 Wake word → comando → acción
    "Hey Jarvis" (S09 on) -> S04 listening -> ASR -> router (VA action | assistant skill | phone control | translator | dictaphone) -> ejecución -> S04 listening
    happy path clicks: 0 (voz)
    edge: ASR baja confianza → "¿Cuál?" / repetición; skill sin datos (clima sin ciudad) -> S29; acción requiere permiso nuevo -> S03
```

```
F04 Mostrar números → tocar por número
    "Mostrar números" -> S45 visible -> usuario dice "12" / "Presionar 12" -> AccessibilityService click en nodo 12 -> S45 auto-hide -> S04 listening
    happy path clicks: 0 (voz)
    edge: varios nodos con mismo nombre -> "¿Cuál?" desambiguación; número fuera de rango -> error toast; contenido cambia -> auto-hide
```

```
F05 Cuadrícula → gesto
    "Mostrar cuadrícula" -> S47 visible -> "Tocar 7" / "Arrastrar 3 a 9" / "Deslizar arriba en 5" / "Pellizcar 12" -> gesto en coordenadas -> S47 auto-hide -> S04 listening
    happy path clicks: 0 (voz)
    edge: densidad muy alta -> "Más/Menos cuadrados"; gesto inválido -> ayuda contextual; pantalla rota -> fallback números
```

```
F06 Dictado / Edición de texto
    Campo editable (borde azul) -> "Iniciar edición" -> dictado libre + puntuación hablada -> comandos edición (deshacer, reemplazar, borrar, mover cursor, seleccionar, cortar/copiar/pegar, deletrear PIN) -> "Detener edición" -> S04 listening
    happy path clicks: 0 (voz)
    edge: campo no editable -> "Este campo no admite edición"; PIN bloqueo -> deletreo fonético; contraseña -> "Mostrar contraseña" toggle
```

```
F07 Llamada por voz
    "Llamar a [contacto]" -> desambiguación si varios -> confirmación -> CALL_PHONE -> en llamada: comportamiento configurable (S49) -> "Colgar" / "Responder" -> S04
    happy path clicks: 1 (confirmar)
    edge: sin permiso CALL_PHONE -> S03; varios contactos mismo nombre -> lista numerada; llamada entrante -> "Responder llamada" si configurado
```

```
F08 Abrir app / Buscar en app
    "Abrir [app]" / "Abrir apps" -> launcher -> app -> "Buscar [término] en [Maps/Chrome/YouTube/Gmail/Ajustes]" -> rellena campo búsqueda de la app -> S04
    happy path clicks: 0 (voz)
    edge: app no instalada -> "App no encontrada"; app sin campo búsqueda accesible -> fallback números
```

```
F09 Asistente pregunta-respuesta
    S06 -> voz/texto -> skill routing (clima, web, letras, abrir app, llamar, navegar, timer, hora, calc, multimedia, chistes, traducir, activar/parar escucha) -> respuesta TTS + burbuja -> S06
    happy path clicks: 0 (voz)
    edge: skill offline -> "Necesito conexión"; skill sin config -> S29; intención ambigua -> "¿Te refieres a X o Y?"
```

```
F10 Traducción (voz / cámara / texto)
    S33 -> pestaña Voz: habla -> detecta idioma -> traduce -> TTS resultado; pestaña Cámara: S36 -> captura -> OCR -> overlay -> S37; pestaña Texto: escribe/pega -> traduce -> S39
    happy path clicks: 2-3
    edge: pack offline no descargado -> descarga automática; OCR falla -> reintentar; idioma no soportado -> aviso
```

```
F11 Dictáfono (Record Voice)
    S26 -> "Grabar" -> SpeechRecognizer parciales -> "Detener" -> transcript -> lista -> "Leer en voz alta" (TTS) / copiar / compartir / borrar
    happy path clicks: 3
    edge: grabación larga -> segmentación; sin permiso mic -> S03; TTS falla -> texto only
```

```
F12 Catálogo de comandos / Favoritos
    S11 -> búsqueda / pestañas Grupos/Categorías -> "★" favorito -> S11 muestra favoritos arriba -> "¿Qué puedo decir?" (S50) -> S40
    happy path clicks: 2
    edge: >1000 frases -> paginación virtual; favoritos vacíos -> estado vacío
```

```
F13 Ajustes globales
    S27 -> secciones: Idioma (S30), Asistente (S28), Wake (S09), Overlay (S10), Acceso por voz (S49), Tecla activación (S48), Privacidad, Unidades, Ciudad -> guardar -> aplica en caliente
    happy path clicks: 5-10
    edge: cambio idioma -> recarga modelos ASR/TTS; wake off -> para WakeService; accesibilidad off -> aviso reinicio
```

## Components

| component | variants | states | used on |
|---|---|---|---|
| MicButton | primary, floating, overlay | default, listening, processing, error, muted | S04, S06, S26, S34, S44 |
| FeedbackBar | compact, expanded | listening, paused, transcript, error | S44 (overlay global) |
| NumberOverlay | dense, sparse, edges-only | visible, hidden, auto-hide, disambiguation | S45 |
| LabelOverlay | icons-only, all, contrast-high | visible, hidden, auto-hide | S46 |
| GridOverlay | density-5..20, pinch-enabled | visible, hidden, density-change | S47 |
| CommandCard | basic, favorite, group-header, executable, guide | default, pressed, executing, disabled | S11, S12, S13, S14, S15, S16, S17, S19 |
| ChatBubble | user, assistant, skill-result, error | sending, sent, speaking, thinking | S06, S24 |
| TranslatorView | text, voice, camera | idle, processing, result, error | S33, S34, S36, S37 |
| RecordWaveform | live, playback | recording, paused, playing, stopped | S26 |
| SettingsSection | toggle, slider, picker, radio, deeplink | default, saving, synced | S27, S28, S29, S30, S48, S49 |
| PermissionCard | mic, accessibility, overlay, notifications, contacts, camera, phone | granted, denied, rationale, requesting | S03, S42 |
| StepperTutorial | onboarding, va-tutorial, device-guide | step-1..n, completed, skipped | S03, S43, S21, S22 |
| CommandSearchBar | global, catalog, history | empty, typing, results, voice-input | S11, S24, S25, S38, S50 |
| LanguagePicker | online, offline, downloading | selecting, downloading, ready, failed | S08, S30, S35 |
| SkillChip | weather, web, lyrics, app, call, nav, timer, time, calc, media, joke, translate, listen-control | active, inactive, configuring | S06, S28, S29 |

## Inferred data model

```
Command           { id, trigger_phrases[], action_type, action_payload, group, category, is_favorite, source: "VA"|"FM", priority }
    evidence: S11, S12, S13, S14, assets/noi_dung/commands.json, doc VA comandos
    confidence: high

Skill             { id, name, enabled, config_json, required_permissions[], offline_capable }
    evidence: S06, S28, S29, APK descompilada (AssistantModule skills)
    confidence: high

TranslationRecord { id, source_text, target_text, source_lang, target_lang, mode: "text"|"voice"|"camera", audio_uri?, image_uri?, timestamp, is_favorite }
    evidence: S38, S39, Room schema TranslationEntity, ML Kit Translate/OCR
    confidence: high

ChatMessage       { id, role: "user"|"assistant", content, skill_id?, audio_uri?, timestamp, status: "sending"|"sent"|"error" }
    evidence: S06, S24, Room schema ChatEntity
    confidence: high

VoiceRecord       { id, transcript, audio_uri, duration_ms, timestamp, is_favorite }
    evidence: S26, S25, Room schema RecordEntity
    confidence: high

UserSettings      { language_asr, language_tts, tts_voice, tts_rate, wake_enabled, wake_sensitivity, overlay_enabled, grid_density, numbers_mode: "all"|"textless", labels_mode: "icons"|"all", contrast_level, activation_key_mode: "tap"|"hold", activation_key_shortcut, timeout_seconds, cancel_on_touch, screen_on_behavior: "always"|"unless_stopped"|"never", listen_on_call, keep_active_call, show_keyboard_on_stop, free_uses_per_day: 999999, premium_unlocked: true }
    evidence: S27-S30, S48, S49, DataStore/SharedPreferences keys, premium bypass decision
    confidence: high

WakeWordModel     { id, name, tflite_path, embedding_path, melspectrogram_path, version, is_active }
    evidence: S09, assets/openWakeWord/, WakeService
    confidence: high

AccessibilityOverlayState { numbers_visible, labels_visible, grid_visible, grid_density, last_content_hash, disambiguation_active, disambiguation_options[] }
    evidence: S44-S47, Voice Access docs, AccessibilityService implementation
    confidence: medium

AppLink           { package_name, label, search_intent_action, search_field_id, is_work_profile }
    evidence: S07, S08, "Abrir [app] / Buscar en [app]" docs VA
    confidence: guess

Contact           { id, name, phones[], emails[], is_favorite }
    evidence: S07 (llamadas/contactos), READ_CONTACTS perm, skill llamar
    confidence: medium
```

Relationships:
- User 1-n Command (favorites)
- User 1-n TranslationRecord
- User 1-n ChatMessage
- User 1-n VoiceRecord
- User 1-1 UserSettings
- User 1-1 WakeWordModel (active)
- Command 1-n Skill (algunos comandos invocan skills)
- TranslationRecord n-1 Language (source/target)

## Feature matrix

See `features.csv`. Must: 100, should: 67, could: 28, skip: 25.

## Out of scope (cannot or should not be cloned)

- Integración real con Gemini / "Hey Google" de Google (servidores propietarios, requiere cuenta Google, circle search, skills server-side).
- Control real de altavoces Alexa/Echo/Show/iRobot/Ring/Skype (solo guía textual, sin API pública).
- SDKs de anuncios (AdMob, AppLovin MAX, Meta, Pangle, Mintegral) y Adjust (tracking).
- Billing / Play Billing / productos `voicecommand.premium`, `saleoff-50`, cuota `free_uses_per_day=2` (en la réplica todo ilimitado y gratis).
- App falsa de Uptodown (com.uptodown) que el usuario tenía como Voice Access.
- Funciones que dependen de servidores de Google (búsqueda con círculo, algunas skills cloud, descarga modelos ASR oficiales de Google — usaremos alternativas on-device).
- Contenido con licencia (iconos, sonidos, textos de Google, assets de FM App Studio).
- Retention / oferta al desinstalar (S41).
- Pantallas Premium/Offer (S31, S32) — no existen en la réplica.

## Size

Screens: 50 (S01-S50, con S31/S32/S41 = skip), Flows: 13 (F01-F13), Entities: 10.
Hard parts: AccessibilityService + overlay pipeline (números/etiquetas/cuadrícula/gestos/dictado) con bajo latencia; wake word on-device (OpenWakeWord TFLite) en foreground service; ASR continuo offline (SpeechRecognizer + descarga modelos); fusión de dos catálogos de comandos (VA + FM) sin colisiones; traductor 3 modos con ML Kit offline packs; TTS multilenguaje; permisos runtime + accesibilidad + overlay + foreground mic + boot.
Size: XL (4-6 meses equipo 2-3 devs; accesibilidad + voz on-device son los cuellos de botella).