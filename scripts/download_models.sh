#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
ASSETS="$ROOT/app/src/main/assets"
TMP="$ROOT/.model-download"
mkdir -p "$ASSETS" "$TMP"
fetch() {
  local url="$1" out="$2"
  if command -v curl >/dev/null 2>&1; then curl -fL --retry 3 "$url" -o "$out"
  elif command -v wget >/dev/null 2>&1; then wget -O "$out" "$url"
  else echo "Install curl or wget first." >&2; exit 1; fi
}
install_model() {
  local name="$1" url="$2"
  local archive="$TMP/$name.zip" dest="$ASSETS/$name"
  echo "Downloading $name ..."
  fetch "$url" "$archive"
  rm -rf "$dest" "$TMP/extract-$name"
  mkdir -p "$TMP/extract-$name" "$dest"
  unzip -q "$archive" -d "$TMP/extract-$name"
  local root
  root="$(find "$TMP/extract-$name" -mindepth 1 -maxdepth 1 -type d | head -n 1)"
  if [ -z "$root" ]; then echo "Invalid model archive: $name" >&2; exit 1; fi
  cp -a "$root"/. "$dest"/
  echo "$name installed in app assets."
}
install_model "model-fa" "https://alphacephei.com/vosk/models/vosk-model-small-fa-0.42.zip"
install_model "model-en" "https://alphacephei.com/vosk/models/vosk-model-small-en-us-0.15.zip"
rm -rf "$TMP"
echo "Both offline models are ready. Rebuild the Android app; models will be packaged inside the APK."
