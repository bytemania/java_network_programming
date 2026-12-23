#!/usr/bin/env bash
# Runs HeartbeatServer and three HeartbeatClients (Listings ch3-hb-server and ch3-hb-client):
#   A idles 3 s and says BYE; B is frozen with kill -STOP (a hung client); C loses a frozen server.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
CLASSES="$ROOT/chapter03-tcp/build/classes/java/main"
PORT="${1:-5052}"
SERVER_PID=""
SERVER_LOG="$(mktemp -t hb-server.XXXXXX)"

cleanup() {
    [[ -n "$SERVER_PID" ]] && { kill -CONT "$SERVER_PID" 2>/dev/null; kill "$SERVER_PID" 2>/dev/null; } || true
    rm -f "$SERVER_LOG"
}
trap cleanup EXIT

"$ROOT/gradlew" -p "$ROOT" :chapter03-tcp:classes -q

java -cp "$CLASSES" com.net.ch3.HeartbeatServer "$PORT" > "$SERVER_LOG" &
SERVER_PID=$!
for _ in $(seq 1 50); do
    nc -z 127.0.0.1 "$PORT" 2>/dev/null && break
    sleep 0.1
done

echo "=== client A (idle 3 s) ==="
java -cp "$CLASSES" com.net.ch3.HeartbeatClient "$PORT" 3

echo
echo "=== client B (idle 8 s, frozen at 2.5 s for 5 s) ==="
java -cp "$CLASSES" com.net.ch3.HeartbeatClient "$PORT" 8 &
CLIENT_PID=$!
sleep 2.5; kill -STOP "$CLIENT_PID"
sleep 5;   kill -CONT "$CLIENT_PID"
wait "$CLIENT_PID" || true

echo
echo "=== client C (idle 8 s, server frozen at 2.5 s) ==="
java -cp "$CLASSES" com.net.ch3.HeartbeatClient "$PORT" 8 &
CLIENT_PID=$!
sleep 2.5; kill -STOP "$SERVER_PID"
wait "$CLIENT_PID" || true
kill -CONT "$SERVER_PID"
sleep 1

echo
echo "=== server log ==="
cat "$SERVER_LOG"
