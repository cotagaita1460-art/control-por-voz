# Cobertura de Voice Access

Referencia: guía pública de comandos y ajustes de Google consultada el 12/12/2026 y análisis del APK 17.1 del S20 Ultra. «Implementado» indica código presente; no implica paridad completa ni que haya superado pruebas con voz.

| Área | Estado en Control por voz | Verificación o faltante |
|---|---|---|
| Reconocimiento continuo | Parcial | Captura propia y proveedor Google con resultados segmentados; pendiente prueba hablada de extremo a extremo y recuperación de errores. |
| Abrir apps y alias | Parcial | Se comprobó apertura por orden escrita; falta prueba hablada y gestión completa de homónimos y perfiles. |
| Atrás, inicio, recientes, notificaciones, ajustes rápidos | Parcial | Implementadas acciones globales; falta prueba sistemática hablada. |
| Bloqueo, captura de pantalla y menú de apagado | Parcial | Acciones globales implementadas; no probadas. El menú no apaga automáticamente. |
| Volumen multimedia | Parcial | Subir y bajar probados por escrito en S20 Ultra; silenciar y activar sonido implementados sin probar. Falta controlar por separado timbre, alarma y llamadas. |
| Reproducir, pausar, siguiente, anterior | Parcial | Pausa escrita llegó a la sesión YouTube; no se verificó cambio de reproducción real, otras aplicaciones ni todas las órdenes. |
| Tocar controles por etiquetas | Parcial | Texto, descripción y pistas accesibles; selección por etiqueta en Waze no se verificó. Sin OCR de texto visible ni reconocimiento de iconos. |
| Mantener pulsado por etiqueta | Parcial | Implementado; falta prueba en dispositivo. |
| Deslizar en cuatro direcciones | Parcial | Implementación de gestos; falta verificación funcional y soporte de objetivo concreto. |
| Desplazamiento | Parcial | Vertical sobre primer nodo desplazable; faltan horizontal, objetivos concretos, principio y final. |
| Dictado | Parcial | Inserción en selección/cursor de campo enfocado, sin contraseñas; falta prueba y edición conversacional. |
| Seleccionar todo, copiar, cortar, pegar, borrar todo | Parcial | Implementado para campos editables enfocados; falta prueba. No hay eliminación/cursor por frase, deshacer o puntuación dictada. |
| Pausar escucha | Parcial | «Dejar de escuchar», botón y notificación; reactivación automática, tecla física y temporizador no implementados. |
| Números y cuadrícula | Excluido | El usuario indicó que los números no son útiles; se prioriza selección por etiquetas. |
| OCR y reconocimiento de iconos | Pendiente | No implementado. |
| Llamadas, contactos, búsqueda en apps | Pendiente | No implementado. |
| Ampliación, arrastrar y pellizcar | Pendiente | No implementado. |
| Wi-Fi, Bluetooth y ajustes específicos | Pendiente | No implementado; sujeto a restricciones de Android y permisos. |
| Inicio automático, bloqueo, idiomas y ajustes avanzados | Pendiente | No implementados o sin paridad. |
| Ayuda y comentarios en pantalla | Parcial | Ejemplos en pantalla; faltan catálogo completo, tutorial y mensajes de diagnóstico. |

Próximas pruebas prioritarias: reconocimiento con voz real; selección por etiquetas en Waze; navegación entre apps; gestos; edición en un campo de prueba; y reproducción/pausa con sesión activa. La función de audio debe probarse también con Voice Access detenido para evitar competencia por el micrófono.
