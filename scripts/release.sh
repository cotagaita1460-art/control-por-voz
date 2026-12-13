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

# 1. La entrada de versión se escribe antes de publicar, no después.
grep -q "^## v$VER" VERSIONES.md || { echo "falta la sección '## v$VER' en VERSIONES.md"; exit 1; }

# 2. Token, con los mismos respaldos que la memoria.
TOKEN=${GITHUB_TOKEN:-${GHTOKEN:-}}
if [ -z "$TOKEN" ] && [ -f "$HOME/.config/opencode/.env" ]; then
  TOKEN=$(grep -m1 '^GITHUB_TOKEN=' "$HOME/.config/opencode/.env" | cut -d= -f2-)
fi
[ -n "$TOKEN" ] || { echo "falta GITHUB_TOKEN"; exit 1; }
auth=(-H "Authorization: token $TOKEN" -H "Accept: application/vnd.github+json")

# 3. No se publica dos veces la misma versión.
code=$(curl -s -o /dev/null -w '%{http_code}' "${auth[@]}" "$API/releases/tags/v$VER")
[ "$code" = 404 ] || { echo "v$VER ya está publicado (HTTP $code)"; exit 1; }

# 4. Compilar solo si el APK de esta versión no está ya archivado.
if [ ! -f "$ARCHIVED" ]; then
  GRADLE=replica/app/build.gradle
  CODE=$(sed -n 's/.*versionCode \([0-9]*\).*/\1/p' "$GRADLE")
  CUR=$(sed -n "s/.*versionName '\([^']*\)'.*/\1/p" "$GRADLE")
  if [ "$CUR" != "$VER" ]; then
    sed -i "s/versionCode [0-9]*/versionCode $((CODE + 1))/; s/versionName '[^']*'/versionName '$VER'/" "$GRADLE"
    echo "versión $CUR (code $CODE) → $VER (code $((CODE + 1)))"
  fi
  (cd replica && gradle -q assembleDebug)
  mkdir -p apk
  cp replica/app/build/outputs/apk/debug/app-debug.apk "$ARCHIVED"
fi
echo "APK $ARCHIVED  sha256 $(sha256sum "$ARCHIVED" | cut -c1-12)…"

# 5. Commit y etiqueta.
git add -A
git diff --cached --quiet || git commit -q -m "release: v$VER"
git tag -f "v$VER" >/dev/null

# 6. Subir el repo (la memoria de este proyecto no la toca).
HDR="AUTHORIZATION: basic $(printf 'x-access-token:%s' "$TOKEN" | base64 -w0)"
git remote get-url origin >/dev/null 2>&1 || git remote add origin "https://github.com/$OWNER/$REPO.git"
git -c http.extraheader="$HDR" push -q origin main
git -c http.extraheader="$HDR" push -q -f origin "v$VER"

# 7. Crear la release con el texto de VERSIONES.md como descripción.
payload=$(python3 - "$VER" <<'PY'
import json, re, sys
ver = sys.argv[1]
text = open('VERSIONES.md', encoding='utf-8').read()
m = re.search(r'^## v' + re.escape(ver) + r'\b.*?(?=^## v|\Z)', text, re.M | re.S)
print(json.dumps({'tag_name': 'v' + ver, 'name': 'v' + ver, 'body': (m.group(0) if m else '').strip()}))
PY
)
REL_ID=$(curl -s "${auth[@]}" -H "Content-Type: application/json" -X POST "$API/releases" -d "$payload" \
  | python3 -c 'import json,sys; print(json.load(sys.stdin).get("id",""))')
[ -n "$REL_ID" ] || { echo "no se pudo crear la release"; exit 1; }

# 8. Subir el APK a la release.
curl -s "${auth[@]}" -H "Content-Type: application/vnd.android.package-archive" \
  --data-binary "@$ARCHIVED" -X POST \
  "https://uploads.github.com/repos/$OWNER/$REPO/releases/$REL_ID/assets?name=$ASSET" \
  | python3 -c 'import json,sys; d=json.load(sys.stdin); print(d.get("browser_download_url") or d)'

echo "listo: v$VER"
echo "enlace fijo: https://github.com/$OWNER/$REPO/releases/latest/download/$ASSET"
