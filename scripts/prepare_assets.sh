#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
ASSETS="$PWD/app/src/main/assets"
mkdir -p "$ASSETS"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
curl -fL --retry 3 --connect-timeout 20 https://alphacephei.com/vosk/models/vosk-model-small-pt-0.3.zip -o "$TMP/model.zip"
unzip -q "$TMP/model.zip" -d "$TMP"
rm -rf "$ASSETS/vosk-pt"
mv "$TMP/vosk-model-small-pt-0.3" "$ASSETS/vosk-pt"
test -f "$ASSETS/vosk-pt/am/final.mdl"
test -f "$ASSETS/vosk-pt/conf/model.conf"
python3 scripts/generate_voice.py
