#!/usr/bin/env bash
# Runs Investigation (Listing ch9-investigation): SickServer (Listing ch9-sickserver) without and
# with a read timeout, examined with netstat and the stack traces. macOS only; loopback only.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

if [[ "$(uname)" != "Darwin" ]]; then
    echo "Investigation reads the netstat of macOS. On Linux try: ss -tn" >&2
    exit 1
fi

echo "=== Investigation ==="
"$ROOT/gradlew" -p "$ROOT" :chapter09-debugging:run -q -PmainClass=com.net.ch9.Investigation
