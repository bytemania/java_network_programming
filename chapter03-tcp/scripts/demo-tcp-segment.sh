#!/usr/bin/env bash
# Runs TcpSegment to generate a pcap file and verifies all eight checksums with tcpdump -vv (Listing ch3-tcpdump).
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
CLASSES="$ROOT/chapter03-tcp/build/classes/java/main"
PCAP="$(mktemp -t handshake.XXXXXX.pcap)"

cleanup() {
    rm -f "$PCAP"
}
trap cleanup EXIT

"$ROOT/gradlew" -p "$ROOT" :chapter03-tcp:classes -q

echo "=== TcpSegment output ==="
java -cp "$CLASSES" com.net.ch3.TcpSegment "$PCAP"

echo
echo "=== tcpdump -r handshake.pcap -n -vv (checksum verification) ==="
tcpdump -r "$PCAP" -n -vv
