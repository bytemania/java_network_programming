#!/usr/bin/env bash
# Runs ModifiedUtf8 (Listing ch10-modifiedutf8), then shows that Python refuses the bytes that
# writeUTF produces (Listing ch10-pyutf). Needs python3. No network.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
command -v python3 >/dev/null || { echo "python3 is needed" >&2; exit 1; }

echo "=== ModifiedUtf8 ==="
"$ROOT/gradlew" -p "$ROOT" :chapter10-interop:run -q -PmainClass=com.net.ch10.ModifiedUtf8

# The error is the expected answer, so only the last line of the traceback is shown.
refused() {
    echo
    echo "\$ python3 -c 'print(bytes.fromhex(\"$1\").decode(\"utf-8\"))'"
    python3 -c "print(bytes.fromhex(\"$1\").decode(\"utf-8\"))" 2>&1 | tail -n 1 || true
}

refused "61 c0 80 62"
refused "ed a0 bc ed bd b5"
