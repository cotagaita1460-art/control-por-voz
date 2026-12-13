# Cobertura de las capturas de Voice Access

Análisis de las 29 imágenes y los dos archivos Markdown de `capturas/`. Las capturas describen el producto de referencia; esta tabla registra el estado de nuestra implementación, no garantiza paridad. Android 10 sigue pendiente de prueba directa. La cuadrícula opcional fue aprobada por el usuario el 13 de diciembre.

| Capturas | Funciones | Estado en v0.10 |
|---|---|---|
| 1–5 | Ayuda, navegación, etiquetas, apps, llamadas, pantalla, volumen | Parcial: implementadas órdenes principales; ayuda general, no contextual; perfiles de trabajo, PIN, control de deslizadores, teclado y Bluetooth pendientes. |
| 6–7 | Tocar y mantener por etiqueta; desplazamientos | Parcial: tocar/mantener y desplazamiento genérico; desplazamiento dirigido a elemento pendiente. |
| 8–10, 27–28 | Cuadrícula y gestos | Parcial: mostrar/ocultar, densidad, ampliar zona, tocar, mantener, deslizar y pellizcar. Arrastre continuo y gestos avanzados pendientes. |
| 11–18, 26 | Dictado, puntuación y edición | Parcial: dictado explícito, puntuación aislada, portapapeles, borrar, selección y cursor básicos, desplazamiento por palabras, inserción antes/después y reemplazo literal. Modo dictado libre, deshacer/rehacer, puntuación integrada en frases, sustitución por rango, mayúsculas, formato correo y selección/borrado por frases pendientes. |
| 19–24 | Ajustes y activación | Parcial: ayuda general, arranque/detención manual y notificación. Botón flotante, temporizador de inactividad configurable, activación al encender pantalla, llamadas, tecla física y preferencias de verbos pendientes. |
| 25 | Mostrar/ocultar etiquetas | Implementado; comprobado por escrito en S20. |
| 29 | Ayuda | Implementada ayuda general; ayuda contextual y tutorial interactivo pendientes. |

Los gestos y comandos dependen de que Android y la aplicación de destino expongan accesibilidad. La entrada por voz usa el reconocedor del sistema; con Android 10–12 puede producir sonidos al reiniciar la escucha.
