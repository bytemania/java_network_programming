#!/usr/bin/env bash
# Runs DerFraming (Listing ch4-der): DER as a frame format, read with Bouncy Castle and a limit.
# Bouncy Castle is on the Gradle runtime classpath (with a 256 MiB heap, as in the book), so the
# class runs through the run task.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== DerFraming ==="
"$ROOT/gradlew" -p "$ROOT" :chapter04-buffers:run -q -PmainClass=com.net.ch4.DerFraming
