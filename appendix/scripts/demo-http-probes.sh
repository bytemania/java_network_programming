#!/usr/bin/env bash
# Runs HttpProbes (Listing apphttp-probes): 27 probes against SocketHttpServer, NioHttpServer
# and the JDK's SimpleFileServer, then 100 honest clients against each of ours. About ten seconds.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
CLASSES="$ROOT/appendix/build/classes/java/main"

"$ROOT/gradlew" -p "$ROOT" :appendix:classes -q

echo "=== HttpProbes ==="
java -cp "$CLASSES" com.net.appb.HttpProbes
