#!/usr/bin/env bash
# Runs WindowFill (Listing ch4-window): a writer fills the kernel buffers, blocks, then follows a slow reader.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
CLASSES="$ROOT/chapter04-buffers/build/classes/java/main"

"$ROOT/gradlew" -p "$ROOT" :chapter04-buffers:classes -q

echo "=== Kernel buffer defaults ==="
if [[ "$(uname)" == "Darwin" ]]; then
    sysctl net.inet.tcp.recvspace net.inet.tcp.sendspace net.inet.tcp.doautorcvbuf
else
    sysctl net.ipv4.tcp_rmem net.ipv4.tcp_wmem net.ipv4.tcp_moderate_rcvbuf
fi

echo
echo "=== WindowFill ==="
java -cp "$CLASSES" com.net.ch4.WindowFill
