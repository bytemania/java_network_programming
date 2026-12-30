#!/usr/bin/env bash
# Appendix app:tda. Puts three thread dumps of HungShop (chapter 9) into hung.log. With
# TDA_JAR=/path/tda-3.2.jar it also checks the SHA-256 value and talks to TDA over MCP by hand
# (Listing apptda-hand). TDA is not downloaded here: get it from
# https://github.com/irockel/tda/releases/tag/3.2. OUT=dir keeps hung.log there.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
CH9="$ROOT/chapter09-debugging/build/classes/java/main"
SHA=3363988aaa54f526fff88ccef30dc520d98e02bc2a58c2381d0e1a45d4f21e1a
"$ROOT/gradlew" -p "$ROOT" :chapter09-debugging:classes -q

DIR="$(mktemp -d)"
SHOP=""
cleanup() {
    if [[ -n "$SHOP" ]]; then
        kill "$SHOP" 2>/dev/null || true
    fi
    rm -rf "$DIR"
}
trap cleanup EXIT
OUT="${OUT:-$DIR}"
mkdir -p "$OUT"
LOG="$(cd "$OUT" && pwd)/hung.log"
: > "$LOG"

java -cp "$CH9" com.net.ch9.HungShop > "$DIR/shop.log" &
SHOP=$!
for _ in {1..50}; do
    grep -q '^process ' "$DIR/shop.log" && break
    sleep 0.1
done
sleep 1
echo "\$ for i in 1 2 3; do jcmd $SHOP Thread.print >> hung.log; sleep 5; done"
for i in 1 2 3; do
    jcmd "$SHOP" Thread.print >> "$LOG"
    sleep 5
done
wc -l "$LOG"

if [[ -z "${TDA_JAR:-}" ]]; then
    echo "Set TDA_JAR=/path/tda-3.2.jar to ask TDA about this file."
    exit 0
fi
echo "$SHA  $TDA_JAR" | shasum -a 256 -c - || { echo "not the file of the book" >&2; exit 1; }

call() {
    echo "{\"jsonrpc\":\"2.0\",\"id\":$1,\"method\":\"$2\",\"params\":$3}"
}
{
    call 1 initialize '{"protocolVersion":"2024-11-05","capabilities":{},"clientInfo":{"name":"sh","version":"1"}}'
    call 2 tools/list '{}'
    call 3 tools/call "{\"name\":\"parse_log\",\"arguments\":{\"path\":\"$LOG\"}}"
    call 4 tools/call '{"name":"get_summary","arguments":{}}'
    call 5 tools/call '{"name":"check_deadlocks","arguments":{}}'
    sleep 10    # TDA stops when its input ends
} | java -Djava.awt.headless=true -jar "$TDA_JAR" --mcp | cut -c1-300
