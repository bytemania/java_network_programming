#!/usr/bin/env bash
# Runs LineFraming (Listing ch4-lines): BufferedReader.readLine against a strict CR LF reader.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
CLASSES="$ROOT/chapter04-buffers/build/classes/java/main"

"$ROOT/gradlew" -p "$ROOT" :chapter04-buffers:classes -q

echo "=== LineFraming ==="
java -cp "$CLASSES" com.net.ch4.LineFraming
