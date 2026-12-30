#!/usr/bin/env bash
# Talking to LineShop (Listing ch10-lineshop) with printf, nc and xxd (Listing ch10-ncsession):
# commands, an accent as UTF-8 and as Latin-1, the bytes of an answer and a line that never ends.
# PORT=... changes the port. Loopback only.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
CLASSES="$ROOT/chapter10-interop/build/classes/java/main"
PORT="${PORT:-7100}"
for tool in java nc xxd; do
    command -v "$tool" >/dev/null || { echo "$tool is needed" >&2; exit 1; }
done
if nc -z 127.0.0.1 "$PORT" 2>/dev/null; then
    echo "Port $PORT is in use; choose another one with PORT=..." >&2
    exit 1
fi
"$ROOT/gradlew" -p "$ROOT" :chapter10-interop:classes -q

LOG="$(mktemp)"
SHOP=""
cleanup() {
    if [[ -n "$SHOP" ]]; then
        kill "$SHOP" 2>/dev/null || true
    fi
    rm -f "$LOG"
}
trap cleanup EXIT

java -cp "$CLASSES" com.net.ch10.LineShop "$PORT" > "$LOG" 2>&1 &
SHOP=$!
for _ in {1..50}; do
    nc -z 127.0.0.1 "$PORT" 2>/dev/null && break
    sleep 0.1
done
kill -0 "$SHOP" 2>/dev/null || { cat "$LOG" >&2; exit 1; }
echo "\$ java com.net.ch10.LineShop $PORT &"

# run command: shows the command, then runs it.
run() {
    echo "\$ $1"
    bash -c "$1" || true
}

NC="nc -w 1 127.0.0.1 $PORT"
run "printf 'PRICE tea\nORDER 2 tea\nprice tea\n' | $NC"
run "printf 'PRICE th\303\251 vert\r\nPRICE th\351 vert\r\n' | $NC"
run "printf 'PRICE tea\n' | $NC | xxd"
run "head -c 300 /dev/zero | $NC"
sleep 0.5
grep '^closed: line' "$LOG"    # what the server says about the last one
