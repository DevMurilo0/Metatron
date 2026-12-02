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
MODEL="$ASSETS/vosk-pt"
if [[ -s "$MODEL/final.mdl" && -s "$MODEL/mfcc.conf" ]]; then
  echo "Validated Vosk V1 model layout"
elif [[ -s "$MODEL/am/final.mdl" && -s "$MODEL/conf/model.conf" ]]; then
  echo "Validated Vosk V2 model layout"
else
  echo "Invalid model layout" >&2
  find "$MODEL" -maxdepth 3 -type f >&2
  exit 1
fi
python3 scripts/generate_voice.py
