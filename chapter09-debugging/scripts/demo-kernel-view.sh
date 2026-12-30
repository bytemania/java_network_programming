#!/usr/bin/env bash
# Runs KernelView (Listing ch9-kernelview): CLOSE_WAIT, a full Recv-Q and a full Send-Q, as
# netstat shows them. macOS only; loopback only.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

if [[ "$(uname)" != "Darwin" ]]; then
    echo "KernelView reads the netstat of macOS. On Linux try: ss -tn" >&2
    exit 1
fi

echo "=== KernelView ==="
"$ROOT/gradlew" -p "$ROOT" :chapter09-debugging:run -q -PmainClass=com.net.ch9.KernelView
