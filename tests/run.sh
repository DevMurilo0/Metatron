#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
OUT=$(mktemp -d)
trap 'rm -rf "$OUT"' EXIT
javac -encoding UTF-8 -d "$OUT" app/src/main/java/com/metatron/assistant/{Command,ContactNumbers}.java tests/CommandTest.java
java -cp "$OUT" CommandTest
