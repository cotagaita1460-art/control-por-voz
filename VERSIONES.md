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

## v0.2 — 2026-12-12

Preparada para publicar; el número interno lo cambia `scripts/release.sh` al publicar.

**Qué se hizo:**
- Llamadas por nombre exacto/parcial o número; no elige contactos ambiguos ni uno de varios números. Solicita contactos y llamadas una vez; sin permiso abre el marcador y avisa.
- Hora por voz sintética en español y notificación (actualiza la de escucha cuando está activa).
- Temporizador propio en minutos/segundos con AlarmManager inexacto, cancelación, receptor privado, notificación sonora y voz al terminar.
- Calculadora aritmética sin evaluación dinámica: paréntesis, signos, coma decimal y resto `%`; entradas inválidas reciben una respuesta de error.
- Edición del campo enfocado: selección total, copia/corte/pegado, borrar selección o palabras, cursor al principio/final y reemplazo de texto. Confirmaciones por voz y avisos ante límites de accesibilidad.
- Catálogo «qué puedo decir / hacer» agrupado por función, disponible desde órdenes escritas y habladas.
- Publicación: primero draft, subida HTTP 201 y consulta del asset `uploaded`, luego publicación. Validación interna del APK archivado y recompilación limpia si no coincide. Sin staging indiscriminado ni etiquetas/push forzados; errores HTTP/git detienen el proceso.
- Documentada la descarga privada y corregida la referencia de captura propia a API 33 / Android 13.

**Problemas detectados y solución:** el temporizador escrito anterior abría otra app y no compartía ejecución con voz; ahora ambos usan el mismo asistente. La selección total podía confundirse con una etiqueta: la edición se despacha antes de tocar etiquetas. La publicación podía dejar releases sin APK o reutilizar un APK de otra versión: se añadieron las guardas anteriores.

Probado: compilación local (gradle assembleDebug)

También probado: `bash -n scripts/release.sh`; auto-chequeos Java de aritmética y rangos de palabras. Sin dependencias nuevas.

Sin probar: teléfono (pendiente usuario)

**Límites:** temporizador inexacto, reemplaza al anterior y no sobrevive al reinicio; sonido sujeto a permisos/notificaciones y No molestar. TTS requiere voz española instalada. Palabras separadas por espacios; reemplazo literal distingue mayúsculas y acentos. Edición depende de las acciones que exponga la app; corte/borrado mediante pegado vacío requiere prueba real en cada editor. Publicación HTTP y permisos/llamadas reales pendientes; no se ejecutó release.sh ni se instaló este build.

## v0.3 — 2026-12-12

**Versión:** 0.3 (versionCode 3). Corrección de estabilidad crítica: el servicio de accesibilidad se caía al habilitarse (signal 9 / SIGKILL), dejando el teléfono lento por ciclos de crash/restart.

**Qué se hizo:**
- Completado `res/xml/accessibility_service.xml` con flags requeridos: `typeAllMask`, `canRequestTouchExplorationMode`, `canRequestEnhancedWebAccessibility`, `canRequestFilterKeyEvents`, `isAccessibilityTool="true"`. Eliminado atributo inválido `accessibilityFlags`.
- Inicialización perezosa (lazy) de `LabelOverlay` y `AssistantCommands` en `ControlService.onServiceConnected` para evitar trabajo pesado en el arranque.
- Protección `catch (Throwable)` en `onServiceConnected` y `onDestroy` con logging de errores.
- TTS defensivo en `SpeechOutput` y `AssistantCommands`: `TextToSpeech` envuelto en try-catch; si falla, `speak()`/`say()` hacen no-op silencioso.
- Build reproducible y servicio estable tras reinstalar limpio.

**Probado:** servicio de accesibilidad arranca, enlaza y no crashea (log "Servicio de accesibilidad conectado; inicialización diferida"). No hay "Crashed service" ni signal 9 en logcat.

**Sin probar:** comandos de voz/etiquetas/gestos en Waze; estabilidad prolongada; ausencia de pitido.

## v0.4 — 2026-12-12

Corrección del control multimedia: seleccionar una sesión activa de reproducción mediante el acceso de Android a notificaciones y enviarle los comandos directamente, en lugar de depender de la sesión por defecto. La app explica el permiso y no almacena notificaciones. Se añaden variantes de comandos; subir y bajar volumen multimedia siguen usando el canal del sistema.

**Problema:** Android enviaba comandos al reproductor predeterminado de teclas, que en el S20 podía ser YouTube detenido aun con otra app multimedia activa.

**Probado:** compilación e instalación en S20 Ultra (Android 13); con acceso a notificaciones habilitado, una sesión de prueba recibió y procesó pausa, reproducir, siguiente y anterior; la aplicación de música existente pasó de pausada a reproducción y volvió a pausa mediante órdenes escritas. Sin el permiso, la app solicita activarlo. La app de prueba se desinstaló. El volumen multimedia permaneció en 0 durante la prueba con música.

**Pendiente:** prueba con órdenes habladas, con reproductores adicionales y con múltiples sesiones reproduciendo. El micrófono de Control por voz figura sin permiso en el teléfono; la escucha de voz debe volver a habilitarse desde la app. Android concede al servicio acceso a notificaciones cuando se activa el control; este servicio no las lee ni las almacena.

## v0.5 — 2026-12-13

**Corrección:** el dictado distingue la sugerencia de un campo vacío del contenido real usando la propiedad de accesibilidad de Android; conserva el texto real y la selección.

**Probado:** compilada e instalada en S20 Ultra. En un campo de prueba con sugerencia, la orden escrita «escribir Paris» produjo «Paris»; repetir la orden produjo «ParisParis», conservando contenido real. La app temporal de prueba se desinstaló y el servicio de accesibilidad sigue habilitado.

**Pendiente:** probar por voz y en el campo concreto de la app de música; el permiso de micrófono figura denegado.

## v0.6 — 2026-12-13

Opciones numeradas temporales cuando una etiqueta coincide con varios controles, respuesta por número y cancelación. Comandos de silencio y restauración del sonido multimedia ampliados.

Probado en S20 con órdenes escritas y una app temporal: dos botones iguales mostraron 1 y 2; «opcion 2» activó el segundo. «mute» cambió STREAM_MUSIC de Muted false a true y «quitar silencio» volvió a false. Micrófono y voz no probados.

Problema detectado: la primera pregunta hablada puede omitirse si el motor TTS aún inicia. Se corrige en la versión siguiente.

## v0.7 — 2026-12-13

Conserva la selección numerada y el control de silencio de v0.6. La pregunta hablada espera a que termine de inicializarse el sintetizador y se cancela al elegir o cancelar; acepta además «la primera», «la segunda» y «la tercera».

**Probado:** compilada e instalada en S20. Una app temporal con dos botones iguales recibió la orden escrita «tocar Arjona»; el log registró dos coincidencias y el inicio de la respuesta hablada. «la primera» activó el primer botón. En v0.6 se probaron «opcion 2» y mute/quitar silencio (STREAM_MUSIC false→true→false). Se desinstaló la app temporal.

**Pendiente:** reconocimiento por voz, comportamiento en la app de música de la captura y escucha audible; el volumen multimedia estaba en 0 y RECORD_AUDIO figura denegado. Los números duran 60 segundos y se invalidan si cambia la ventana o la opción. El silencio afecta al sonido multimedia.

## v0.8 — 2026-12-13

**Android 10 y etiquetas:** se revisaron las APIs y permisos; `minSdk 26` permite instalar en Android 10 (API 29). El modo de reconocimiento compatible ya no detiene la escucha por acumulación de silencios. El texto de las etiquetas se actualiza al cambiar el contenido o desplazarse y se oculta al pedirlo; la selección numerada conserva el modo de etiquetas.

**Probado:** lintDebug y assembleDebug exitosos; instalada en S20 con Android 13. Con órdenes escritas en una app temporal, «mostrar etiquetas» mostró los nombres de dos botones; al cambiar el texto de un botón se actualizó su etiqueta; «ocultar etiquetas» quitó ambas. La app temporal se eliminó.

**Limitaciones:** pendiente ejecutar en Android 10 y probar comandos hablados; permiso de micrófono denegado. Android 10–12 usa el reconocimiento compatible de Google y puede emitir sonidos al reiniciar la escucha. La disponibilidad de etiquetas depende de lo que expone cada app al servicio de accesibilidad.

## v0.9 — 2026-12-13

Primera implementación de cuadrícula opcional y ampliación de órdenes de edición. **Problema:** en la prueba inicial del S20 la cuadrícula se mostró, pero el toque no activó el botón esperado. La prueba también seleccionó una celda fuera del botón, por lo que no basta para atribuir el fallo. Se observó que los gestos no compensaban la posición de la ventana bajo la barra de estado y se corrige en la siguiente versión.

Lint y build pasaron; edición y voz pendientes de prueba. Véase replica/cobertura-capturas.md para funciones pendientes.

## v0.10 — 2026-12-13

Cuadrícula opcional a pedido: mostrar/ocultar, elegir números para reducir la zona, tocar o mantener una celda, cambiar densidad, deslizar y pellizcar; se ajustan las coordenadas a la posición real de la ventana. Ampliados comandos de puntuación, cursor y selección por palabras e inserción antes/después de frases. Ayuda y variantes de navegación actualizadas.

**Probado:** lintDebug y assembleDebug exitosos; instalada en S20. En una app temporal, tras mostrar la cuadrícula y reducir dos veces la zona 1, «tocar 7» activó el segundo botón; «inserta gran antes de mundo» produjo «hola gran mundo», y «pon el cursor al final» más «punto» produjo «hola gran mundo.». App temporal desinstalada. Pruebas con órdenes escritas.

**Pendiente:** prueba de comandos hablados, cuadrícula con gestos distintos al toque y Android 10. Las capturas incluyen muchas otras funciones aún no implementadas: consultar replica/cobertura-capturas.md.

## v0.11 — Panel y chanchito

Panel oscuro con controles de voz y personalización del compañero. El chanchito flotante se puede arrastrar, abrir el panel al tocarlo y ajustar en tamaño y opacidad. Reacciona a eventos de escucha, síntesis de voz y audio multimedia activo.

Prueba en S20 con Android 13. Se abrió la personalización, se habilitó la mascota, se arrastró sobre Inicio y un toque volvió al panel. Compilación y lint correctos. Pendientes las pruebas de voz, música y Android 10.

## v0.12 — Chanchito sobre otras aplicaciones

El compañero muestra el texto reconocido y reacciona a cambios de reproducción y pausa de la sesión multimedia con acceso habilitado. Tocar el personaje inicia la escucha desde la aplicación abierta. Nuevo retrato de chanchito robot.

S20 Android 13: Music pasó de reproducción a pausa y se vio el globo «Música en pausa». Al tocar el chanchito se inició ListeningService y Music siguió en primer plano. Compilación y lint exitosos. Pendientes prueba hablada completa y Android 10.

## v0.13 — Expresiones del chanchito

Animación por deformación del retrato original: parpadeo, respiración, orejas atentas, gesto pensativo, movimiento de mandíbula durante síntesis, balanceo con música y saludo al tocar. Las expresiones se pueden probar en Mi chanchito. Respeta la desactivación de animaciones en Android.

Lint y compilación exitosos. Instalada en S20 y grabada la vista previa Hablando. Pendiente evaluar con diálogo real.

## v0.14 — Chanchito animado

La mascota usa Rive en el panel, en la vista previa de expresiones y como compañero flotante. En el S20 Ultra se comprobó el movimiento al seleccionar Bailando y la visibilidad sobre la pantalla de inicio. La reacción a una orden hablada queda pendiente de prueba.

El APK publicado coincide con el instalado en el S20 Ultra. SHA-256 `1fb81a6d72937eb8101af737dde90ef45075cb70ee02fdb65ced8f12cdd35efe`.

## v0.15 — Inicio y tutorial

El inicio incorpora la mascota animada, accesos a voz y escritura, y un tutorial de cinco pasos. El tamaño flotante puede ajustarse entre 48 y 240 dp. «Ocultar etiquetas» retira los nombres de inmediato y cancela la selección pendiente.

En el S20 Ultra se recorrió el tutorial, se probó el tamaño máximo y se restauró el valor previo. En Inicio se contaron 15 etiquetas después de la orden escrita de mostrarlas y cero después de ocultarlas. La prueba de reconocimiento con voz real sigue pendiente.

## v0.16 — Abrir Control por voz desde la mascota

Mantené presionado el chanchito flotante para abrir la app. El gesto usa el tiempo de presión larga configurado en Android. El toque corto inicia la escucha y el arrastre mueve la mascota. El tutorial y los ajustes de la mascota describen los tres gestos.

En el S20 Ultra se comprobó que el panel aparece antes de levantar el dedo, que el toque corto inicia el servicio de escucha sobre Inicio y que el arrastre mueve la mascota sin abrir el panel.

## v0.17 — Configuración y colores

Configuración comparte el diseño de Inicio y reúne los ajustes de accesibilidad, mascota y escucha, el tutorial y el botón Actualizar app. Desde allí se abre la última versión publicada en GitHub para descargar el APK. El inicio se simplificó quitando los accesos rápidos a WhatsApp y música. En Apariencia se puede elegir rosa, menta, lavanda o cielo.

En el S20 Ultra se verificó que Menta se conserva al reabrir la app y que los botones de accesibilidad y actualización abren los destinos correspondientes. Después de la prueba se restauró Rosa.

## v0.18 — Dictado en campos con sugerencias

En Android 13 y posteriores, Control por voz usa la conexión con el editor activo para insertar el dictado en el cursor o reemplazar la selección. Si el editor no está disponible o se usa una versión anterior de Android, se comprueba también la sugerencia que expone el campo.

En el S20 Ultra se probaron órdenes escritas en el buscador de música y en Ajustes. Los dos campos recibieron solo el texto solicitado. En música se verificó además la continuación y el reemplazo de una selección. Quedan pendientes la prueba hablada y la verificación en Android 10.

## v0.19 — Dictado en campos de chat

Cuando el editor no ofrece una conexión directa y publica «Mensaje» como texto de ejemplo sin indicar la posición del cursor, el dictado reconoce ese y otros ejemplos habituales de chat.

En el S20 se reprodujo «Mensajehola» con v0.18 en un campo de prueba. Con v0.19 la misma orden escrita produjo «hola». Se comprobó la continuación del dictado y la conservación de «Mensaje» como borrador con el cursor al final. WhatsApp abrió la pantalla de registro. Queda pendiente la prueba hablada en un chat real.

## v0.20 — Hermes Agent y control por voz

Integra la conexión con Hermes Agent en Termux por `http://127.0.0.1:8642/v1`, con configuración de URL, clave y modelo. La comunicación HTTP queda limitada a loopback; los hosts remotos requieren HTTPS. La integración es opcional. Las etiquetas solo se comparten cuando el usuario lo activa; se omiten campos editables y contraseñas, y los toques requieren aprobación. Las acciones se limitan a la lista descrita en [HERMES.md](HERMES.md).

La escucha continua se pausa mientras Control por voz reproduce respuestas para evitar que el micrófono reconozca la propia voz y entre en un ciclo. Se reanuda 700 ms después de terminar la locución. Las órdenes «mostrar etiquetas» y «ocultar etiquetas» se ejecutan localmente y por separado, sin enviarse a Hermes. El usuario confirmó que ambas órdenes muestran y retiran las etiquetas correctamente en el S25 Ultra.

La APK oficial usa `versionCode=24` y `versionName=0.20`. Se conserva v0.19 como versión estable anterior. No se declara compatibilidad probada con Android 10 ni paridad completa con Voice Access.
