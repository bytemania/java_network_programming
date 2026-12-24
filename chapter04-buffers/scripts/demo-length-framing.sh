#!/usr/bin/env bash
# Runs LengthFraming (Listing ch4-length) with a 256 MiB heap, so that a 1 GiB length cannot succeed.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
CLASSES="$ROOT/chapter04-buffers/build/classes/java/main"

"$ROOT/gradlew" -p "$ROOT" :chapter04-buffers:classes -q

# Bouncy Castle (Pack) comes from the Gradle runtime classpath; the run task has -Xmx256m
echo "=== LengthFraming (-Xmx256m) ==="
"$ROOT/gradlew" -p "$ROOT" :chapter04-buffers:run -q -PmainClass=com.net.ch4.LengthFraming
