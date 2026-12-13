# Arquitectura inicial

Android nativo con Java y Gradle; sin servidor ni base de datos. La actividad abre el reconocedor disponible mediante la API pública de Android. El servicio de accesibilidad ejecuta navegación y busca controles visibles tras volver a la app anterior. La apertura de aplicaciones usa el administrador de paquetes y sus intents públicos. No se reutilizan recursos ni código de las apps de referencia.

Riesgos: el reconocedor y la conexión dependen del teléfono; las aplicaciones pueden no exponer controles accesibles; el cambio de foco entre reconocimiento y app anterior puede variar según dispositivo. Los controles pueden tener efectos reales, por lo que el servicio requiere activación explícita en ajustes. Las funciones todavía no probadas figuran como parciales.
