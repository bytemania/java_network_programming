#!/usr/bin/env bash
# Runs SlowReads (Listing ch9-slowreads), which listens to its own JDK Flight Recorder events.
# Then runs it again with -XX:StartFlightRecording and summarises the file with "jfr view"
# (Listing ch9-jfrview). Loopback only.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
CLASSES="$ROOT/chapter09-debugging/build/classes/java/main"
"$ROOT/gradlew" -p "$ROOT" :chapter09-debugging:classes -q

DIR="$(mktemp -d)"
trap 'rm -rf "$DIR"' EXIT

echo "=== SlowReads ==="
java -cp "$CLASSES" com.net.ch9.SlowReads
echo
echo "=== The same without any code: java -XX:StartFlightRecording:filename=slow.jfr ==="
java -XX:StartFlightRecording:filename="$DIR/slow.jfr" -cp "$CLASSES" com.net.ch9.SlowReads
echo
echo "\$ jfr view latencies-by-type slow.jfr"
jfr view latencies-by-type "$DIR/slow.jfr"
