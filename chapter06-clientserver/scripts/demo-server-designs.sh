#!/usr/bin/env bash
# Runs ServerDesigns (Listing ch6-designs): one blocking server, six executors, the same load.
# Takes a few seconds; the iterative design alone needs about two. Bouncy Castle (the login)
# is on the Gradle runtime classpath, so the class runs through the run task.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== ServerDesigns ==="
"$ROOT/gradlew" -p "$ROOT" :chapter06-clientserver:run -q -PmainClass=com.net.ch6.ServerDesigns
