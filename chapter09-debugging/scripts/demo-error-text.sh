#!/usr/bin/env bash
# Runs ErrorText (Listing ch9-errortext) twice: with the default settings, and with
# jdk.includeInExceptions=hostInfo, so that Java adds the address by itself.
# Loopback only; nothing listens on port 1.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
CLASSES="$ROOT/chapter09-debugging/build/classes/java/main"
"$ROOT/gradlew" -p "$ROOT" :chapter09-debugging:classes -q

echo "=== ErrorText ==="
java -cp "$CLASSES" com.net.ch9.ErrorText
echo
echo "=== ErrorText with -Djdk.includeInExceptions=hostInfo ==="
java -Djdk.includeInExceptions=hostInfo -cp "$CLASSES" com.net.ch9.ErrorText
