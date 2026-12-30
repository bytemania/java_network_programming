#!/usr/bin/env bash
# A Python client (peers/client.py, Listing ch10-clientpy) orders from the Java BinaryShop
# (Listing ch10-binaryshop). PORT=... changes the port. Needs python3. Loopback only.
set -euo pipefail

MODULE="$(cd "$(dirname "$0")/.." && pwd)"
ROOT="$(cd "$MODULE/.." && pwd)"
PORT="${PORT:-7200}"
for tool in java nc python3; do
    command -v "$tool" >/dev/null || { echo "$tool is needed" >&2; exit 1; }
done
if nc -z 127.0.0.1 "$PORT" 2>/dev/null; then
    echo "Port $PORT is in use; choose another one with PORT=..." >&2
    exit 1
fi
"$ROOT/gradlew" -p "$ROOT" :chapter10-interop:classes -q
export PYTHONDONTWRITEBYTECODE=1

LOG="$(mktemp)"
SHOP=""
cleanup() {
    if [[ -n "$SHOP" ]]; then
        kill "$SHOP" 2>/dev/null || true
    fi
    rm -f "$LOG"
}
trap cleanup EXIT

java -cp "$MODULE/build/classes/java/main" com.net.ch10.BinaryShop "$PORT" > "$LOG" 2>&1 &
SHOP=$!
for _ in {1..50}; do
    nc -z 127.0.0.1 "$PORT" 2>/dev/null && break
    sleep 0.1
done
kill -0 "$SHOP" 2>/dev/null || { cat "$LOG" >&2; exit 1; }

echo "=== client.py ==="
python3 "$MODULE/peers/client.py" "$PORT"

sleep 0.5
echo
echo "=== BinaryShop ==="
cat "$LOG"
