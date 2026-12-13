# Traspaso Codex → OpenCode: Control de Celular por Voz

Fecha: 12/12/2026. Contexto resumido de la conversación; los archivos y pruebas mandan sobre cualquier descripción. Antes de cambiar nada, leer `AGENTS.md`, `MEMORY.md`, `replica/ambas-apps.md` y el final de `replica/build-log.md`. No confundir hechos comprobados con funciones implementadas pero sin probar.

## Objetivo y preferencias del usuario
Crear una sola app Android que combine funcionalidad de Voice Access de Google 17.1 y FM Voice Command 1.3.2. Sin anuncios, compras, cuotas ni cuentas. En español; entorno Android Java/Gradle. El usuario quiere control mediante **etiquetas expuestas por las apps**, y dijo expresamente que la numeración no le es útil. «Mostrar etiquetas» y «ocultar etiquetas» deben funcionar. No reintroducir números/cuadrícula sin indicación del usuario. No copiar código, recursos, modelos o texto de las apps originales al producto.

El reconocimiento debe utilizar Google del sistema. El usuario comprobó que el motor local anterior no le resultaba útil (p. ej. Waze → «weiss»), por lo que se retiró Vosk. La app incluye alias configurables y equivalencia para Waze. El usuario exige escucha continua **sin pitidos repetidos**. Antes del traspaso, la versión de captura propia de audio con recognizer de Google en español del dispositivo cargó el paquete SODA es-US y procesó segmentos continuos; esto no prueba que se hayan entendido y ejecutado órdenes habladas. Filtrar resultados vacíos evitó los mensajes «No pude ejecutar:» vacíos. El usuario estaba lejos del teléfono y no pudo hacer la prueba hablada solicitada.

## Estado y evidencia
- Proyecto: `/mnt/raid10/Proyectos IA/clonado de apk/control de celular por voz`; app en `replica/`, paquete `ar.com.controlvoz`; repo git público indicado en `README.md`.
- S20 Ultra `SM-G988B`, Android 13; dos conexiones al mismo dispositivo. Usar `adb -s R5CN606EP9T`. Voice Access original también está habilitado y puede competir por el micrófono; no cambiar sus ajustes sin restaurar el estado previo.
- Instalación observada en esta revisión: versión 0.1, `lastUpdateTime=2026-12-12 19:32:11`; el APK local puede no coincidir byte por byte. Estado de código y APK archivados/publicados: ver `VERSIONES.md` y `git log`; no suponer que un build distinto es igual al instalado.
- Comprobado por escrito: abrir Calculadora y Waze mediante alias; volumen multimedia 15→14→15; Android entregó `KEYCODE_MEDIA_PAUSE` a la sesión de YouTube, sin evidencia de que se hubiera detenido un video.
- Implementación existente, no verificada de extremo a extremo: acciones globales, gestos, dictado/edición, detección de texto/descripción/pista de nodos, overlay de etiquetas y captura audio propia con `RecognizerIntent.EXTRA_AUDIO_SOURCE`. Faltan pruebas reales de comandos hablados, selección de Waze, gestos, estabilidad y eliminación del pitido. Ojo: el último cambio al overlay compara paquete activo para evitar ocultar etiquetas por eventos intermedios; no se verificó visualmente después de ese último cambio.
- En Waze, el texto visual «¿Adónde vas?» no figuraba como texto en el árbol, pero un contenedor exponía `START_STATE_SEARCH_FIELD`. La app intenta interpretarlo como «Buscar»; no se demostró que la acción pulse el control. No hay OCR general ni reconocimiento visual de iconos.
- Un intento de orden escrita volvió a la app anterior antes de que el servicio estuviera disponible; la app ahora reintenta durante 7 s. Se observó resultado de la acción «mostrar etiquetas» verdadero en un build previo, pero el overlay desaparecía; el último cambio para mantenerlo visible aún requiere prueba. El build local final de Codex pasó, pero en esta revisión no se instaló ni se verificó en el S20.

## Entradas principales
- `replica/app/src/main/java/ar/com/controlvoz/ControlService.java`: comandos de accesibilidad, etiquetas, volumen y multimedia.
- `LabelOverlay.java`: etiquetas de nodos, conversión de algunas descripciones técnicas, superposición y limpieza.
- `ListeningService.java` y `AudioFeed.java`: captura, reconocedor, estados y notificación.
- `MainActivity.java` y `AppAliases.java`: interfaz, comandos escritos y alias.
- `replica/ambas-apps.md`: inventario comparativo basado en artefactos; corrige cifras antiguas de recon.
- `replica/cobertura-voice-access.md`, `replica/features.csv`, `replica/build-log.md`: progreso, limitaciones y evidencia. `analysis/voiceaccess-17/informe.md` es local/ignorado por git.
- Reglas del repo: una tarea/un dueño, escribir `EN CURSO` antes de modificar, no pisar trabajo ajeno ni instalar en paralelo. Cierre y publicación según `AGENTS.md`; no ejecutar `scripts/release.sh` sin evaluar su efecto externo y autorización aplicable.

## Siguiente trabajo solicitado
1. Verificar mediante pruebas reales «mostrar etiquetas» y «ocultar etiquetas» sobre Ajustes y Waze; comprobar persistencia, limpieza al cambiar de app y controles con etiquetas duplicadas. No presentar un resultado de `performAction` o de `dispatchGesture` como confirmación de efecto sin observarlo.
2. Resolver «tocar Buscar» / «tocar a dónde vas» en Waze cuando corresponda, usando etiquetas accesibles; si no se exponen, explicar el límite y evaluar una capa visual independiente con consentimiento para captura. No afirmar que OCR exista.
3. Probar voz real, ausencia de pitido y órdenes consecutivas cuando el usuario esté cerca del teléfono. Mostrar qué se entendió sin almacenar ni registrar transcripciones innecesariamente.
4. Relevar y agregar gradualmente la funcionalidad de ambas apps, distinguiendo implementado, probado y pendiente. Pendientes importantes: llamadas, traductor, dictáfono, funciones de asistente, edición completa, iconos y otras opciones. No declarar paridad total antes de tener pruebas.
5. Coordinar con OpenCode mediante `AGENTS.md`, `MEMORY.md` y `replica/build-log.md`; la base de memoria open-context también contiene un contexto de este traspaso.
