# Control por voz

App Android que controla el teléfono por voz: abrir apps, tocar por etiquetas,
desplazarse, dictar, volumen y navegación. Réplica clean-room de Google Voice Access
y FM Voice Command, con todo gratis: sin anuncios, sin compras, sin cuentas.

## Instalar

Descargar en el teléfono y abrir el archivo:

**https://github.com/cotagaita1460-art/control-por-voz/releases/latest/download/control-por-voz.apk**

El repo y las APK son privados: para descargar inicia sesión en GitHub con una cuenta autorizada.

Ese enlace siempre baja la última versión. En el teléfono hay que permitir "instalar
apps desconocidas" para el navegador la primera vez.

## Versiones

Cada versión queda archivada en `apk/` y en [Releases](../../releases), con lo que se
hizo, lo que falló y lo que se probó en `VERSIONES.md`.

## Desarrollo

```bash
cd replica && gradle assembleDebug
scripts/release.sh 0.2      # archiva, compila, etiqueta y publica el APK
```

Reglas para agentes (opencode, Codex): `AGENTS.md`.
