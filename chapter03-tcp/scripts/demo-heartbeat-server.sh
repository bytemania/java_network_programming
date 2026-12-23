#!/usr/bin/env bash
# Starts HeartbeatServer (Listing ch3-hb-server) and talks to it with nc:
# a client that says BYE, and a silent client that the server declares dead after 3 s.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
CLASSES="$ROOT/chapter03-tcp/build/classes/java/main"
PORT="${1:-5051}"
SERVER_PID=""

cleanup() {
    [[ -n "$SERVER_PID" ]] && kill "$SERVER_PID" 2>/dev/null || true
}
trap cleanup EXIT

"$ROOT/gradlew" -p "$ROOT" :chapter03-tcp:classes -q

java -cp "$CLASSES" com.net.ch3.HeartbeatServer "$PORT" &
SERVER_PID=$!

for _ in $(seq 1 50); do
    nc -z 127.0.0.1 "$PORT" 2>/dev/null && break
    sleep 0.1
done

echo "=== client 1: HELLO, PING, BYE (replies from the server) ==="
printf 'HELLO 1\nPING\nBYE\n' | nc -w 2 127.0.0.1 "$PORT"

echo
echo "=== client 2: silent for 5 s; the server closes it after 3 s ==="
sleep 5 | nc -w 6 127.0.0.1 "$PORT" || true
sleep 0.3
