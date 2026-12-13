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

## Documentos

- `replica/ambas-apps.md` — funcionamiento y funciones reales de las dos apps (evidencia
  de los APK). Manda sobre `recon.md`.
- `replica/build-log.md` — bitácora compartida, entradas firmadas.
- `replica/recon.md`, `replica/features.csv`, `replica/cobertura-voice-access.md` — recon.
- `replica/app/src` — 6 clases Java + manifiesto + recursos (9 archivos).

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
