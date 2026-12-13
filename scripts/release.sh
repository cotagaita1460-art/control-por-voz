#!/usr/bin/env bash
# Publica una versión: archiva el APK con su número, lo sube a GitHub y crea la
# release con un enlace fijo para descargarlo en el teléfono.
#
# Uso: scripts/release.sh 0.2
#
# Antes de lanzarlo, la sección "## v0.2" de VERSIONES.md tiene que estar escrita:
# qué se hizo, qué falló, qué se probó y qué no.
#
# Requisitos: GITHUB_TOKEN (en el entorno o en ~/.config/opencode/.env), gradle, git.
set -euo pipefail
cd "$(dirname "$0")/.."

VER=${1:-}
[ -n "$VER" ] || { echo "uso: $0 <version, ej. 0.2>"; exit 1; }
[[ "$VER" =~ ^[0-9]+\.[0-9]+$ ]] || { echo "versión inválida: '$VER' (formato X.Y)"; exit 1; }

OWNER=cotagaita1460-art
REPO=control-por-voz
API="https://api.github.com/repos/$OWNER/$REPO"
ARCHIVED="apk/control-por-voz-$VER.apk"
ASSET=control-por-voz.apk   # nombre fijo: el enlace /latest/download/ nunca cambia
if git show-ref --verify --quiet "refs/tags/v$VER"; then
  echo "la etiqueta local v$VER ya existe; no se sobrescribe"; exit 1
else
  status=$?
  [ "$status" = 1 ] || exit "$status"
fi

# Un archivo con el nombre correcto no garantiza que contenga esa versión.
clean_build=false
if [ -f "$ARCHIVED" ]; then
  tool=""
  for candidate in "${ANDROID_HOME:-$HOME/Android/Sdk}"/build-tools/*/aapt2 "$HOME"/Android/Sdk/build-tools/*/aapt2; do
    if [ -x "$candidate" ]; then tool=$candidate; fi
  done
  if [ -n "$tool" ]; then
    badging=$("$tool" dump badging "$ARCHIVED")
    internal=$(printf '%s\n' "$badging" | sed -n "s/^package:.*versionName='\([^']*\)'.*/\1/p")
  else
    for candidate in "${ANDROID_HOME:-$HOME/Android/Sdk}"/cmdline-tools/*/bin/apkanalyzer "$HOME"/Android/Sdk/cmdline-tools/*/bin/apkanalyzer; do
      if [ -x "$candidate" ]; then tool=$candidate; fi
    done
    [ -n "$tool" ] || { echo "no hay aapt2 ni apkanalyzer en Android/Sdk para verificar el APK archivado"; exit 1; }
    manifest=$("$tool" manifest print "$ARCHIVED")
    internal=$(printf '%s' "$manifest" | python3 -c 'import sys,xml.etree.ElementTree as E; print(E.fromstring(sys.stdin.read()).get("{http://schemas.android.com/apk/res/android}versionName", ""))')
  fi
  [ -n "$internal" ] || { echo "no se pudo leer versionName del APK archivado"; exit 1; }
  if [ "$internal" != "$VER" ]; then
    echo "APK archivado contiene $internal, no $VER; se recompilará desde cero"
    rm -- "$ARCHIVED"
    clean_build=true
  fi
fi

# 1. La entrada de versión se escribe antes de publicar, no después.
grep -q "^## v$VER" VERSIONES.md || { echo "falta la sección '## v$VER' en VERSIONES.md"; exit 1; }

# 2. Token, con los mismos respaldos que la memoria.
TOKEN=${GITHUB_TOKEN:-${GHTOKEN:-}}
if [ -z "$TOKEN" ] && [ -f "$HOME/.config/opencode/.env" ]; then
  TOKEN=$(grep -m1 '^GITHUB_TOKEN=' "$HOME/.config/opencode/.env" | cut -d= -f2-)
fi
[ -n "$TOKEN" ] || { echo "falta GITHUB_TOKEN"; exit 1; }
auth=(-H "Authorization: token $TOKEN" -H "Accept: application/vnd.github+json")
response=$(mktemp)
trap 'rm -f "$response"' EXIT
request() {
  local expected=$1; shift
  local status
  if ! status=$(curl -sS -o "$response" -w '%{http_code}' "${auth[@]}" "$@"); then
    cat "$response" >&2; echo "falló la conexión con GitHub" >&2; exit 1
  fi
  if [ "$status" != "$expected" ]; then
    echo "GitHub HTTP $status (se esperaba $expected)" >&2
    cat "$response" >&2; exit 1
  fi
}

# 3. No se publica dos veces la misma versión.
request 404 "$API/releases/tags/v$VER"

# 4. Compilar solo si el APK de esta versión no está ya archivado.
if [ ! -f "$ARCHIVED" ]; then
  GRADLE=replica/app/build.gradle
  CODE=$(sed -n 's/.*versionCode \([0-9]*\).*/\1/p' "$GRADLE")
  CUR=$(sed -n "s/.*versionName '\([^']*\)'.*/\1/p" "$GRADLE")
  if [ "$CUR" != "$VER" ]; then
    sed -i "s/versionCode [0-9]*/versionCode $((CODE + 1))/; s/versionName '[^']*'/versionName '$VER'/" "$GRADLE"
    echo "versión $CUR (code $CODE) → $VER (code $((CODE + 1)))"
  fi
  if [ "$clean_build" = true ]; then (cd replica && gradle -q clean assembleDebug)
  else (cd replica && gradle -q assembleDebug); fi
  mkdir -p apk
  cp replica/app/build/outputs/apk/debug/app-debug.apk "$ARCHIVED"
fi
echo "APK $ARCHIVED  sha256 $(sha256sum "$ARCHIVED" | cut -c1-12)…"

# 5. Commit y etiqueta.
git add -u
git add -- "$ARCHIVED" scripts/release.sh AGENTS.md README.md VERSIONES.md replica/build-log.md
git add -- replica/app/src/main/java/ar/com/controlvoz/{AssistantCommands,Arithmetic,SpeechOutput,TimerReceiver,TextEditing,WordRange}.java
if git diff --cached --quiet; then :
else
  status=$?
  [ "$status" = 1 ] || exit "$status"
  git commit -q -m "opencode: release v$VER"
fi
git tag "v$VER"

# 6. Subir el repo (la memoria de este proyecto no la toca).
HDR="AUTHORIZATION: basic $(printf 'x-access-token:%s' "$TOKEN" | base64 -w0)"
remotes=$(git remote)
if ! grep -qx origin <<< "$remotes"; then git remote add origin "https://github.com/$OWNER/$REPO.git"; fi
git -c http.extraheader="$HDR" push -q origin main
git -c http.extraheader="$HDR" push -q origin "v$VER"

# 7. Crear la release con el texto de VERSIONES.md como descripción.
payload=$(python3 - "$VER" <<'PY'
import json, re, sys
ver = sys.argv[1]
text = open('VERSIONES.md', encoding='utf-8').read()
m = re.search(r'^## v' + re.escape(ver) + r'\b.*?(?=^## v|\Z)', text, re.M | re.S)
print(json.dumps({'tag_name': 'v' + ver, 'name': 'v' + ver, 'draft': True, 'body': (m.group(0) if m else '').strip()}))
PY
)
request 201 -H "Content-Type: application/json" -X POST "$API/releases" -d "$payload"
REL_ID=$(python3 -c 'import json,sys; print(json.load(open(sys.argv[1]))["id"])' "$response")
[ -n "$REL_ID" ] || { echo "no se pudo crear la release"; exit 1; }

# 8. Subir el APK a la release.
request 201 -H "Content-Type: application/vnd.android.package-archive" \
  --data-binary "@$ARCHIVED" -X POST \
  "https://uploads.github.com/repos/$OWNER/$REPO/releases/$REL_ID/assets?name=$ASSET"
ASSET_ID=$(python3 -c 'import json,sys; print(json.load(open(sys.argv[1]))["id"])' "$response")
request 200 "$API/releases/assets/$ASSET_ID"
python3 - "$response" <<'PY'
import json, sys
data = json.load(open(sys.argv[1]))
if data.get('state') != 'uploaded':
    print('El asset no está uploaded: ' + json.dumps(data), file=sys.stderr)
    sys.exit(1)
PY
request 200 -H "Content-Type: application/json" -X PATCH "$API/releases/$REL_ID" -d '{"draft":false}'

echo "listo: v$VER"
echo "enlace fijo: https://github.com/$OWNER/$REPO/releases/latest/download/$ASSET"
