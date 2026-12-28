#!/usr/bin/env bash
# Runs Server (Listing ch7-server): one server design in a process of its own. For each design,
# one client connects and sends 8 bytes; then a line on the server's input asks for a report of
# its memory (KiB) and its number of threads.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
"$ROOT/gradlew" -p "$ROOT" :chapter07-scalability:classes -q

WORK="$(mktemp -d)"
PID=""
cleanup() {
    [[ -n "$PID" ]] && kill "$PID" 2>/dev/null || true
    rm -rf "$WORK"
}
trap cleanup EXIT

echo "=== Server ==="
for design in platform virtual 1; do
    rm -f "$WORK/in" "$WORK/out"
    mkfifo "$WORK/in" "$WORK/out"
    java -cp "$ROOT/chapter07-scalability/build/classes/java/main" \
        com.net.ch7.Server "$design" 0 <"$WORK/in" >"$WORK/out" &
    PID=$!
    exec 3>"$WORK/in" 4<"$WORK/out"
    read -r port <&4

    exec 5<>"/dev/tcp/127.0.0.1/$port"
    printf '8 bytes!' >&5
    answer="$(dd bs=1 count=8 <&5 2>/dev/null)"
    echo >&3
    read -r memory threads <&4
    echo "$design: port $port, answer '$answer', memory $memory KiB, $threads threads"

    exec 5>&- 3>&- 4<&-          # the end of its input ends the server
    wait "$PID"
    PID=""
done
