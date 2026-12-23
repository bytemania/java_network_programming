#!/usr/bin/env bash
# Runs SocketDefaults (Listing ch3-defaults) and shows the kernel's buffer limits.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
CLASSES="$ROOT/chapter03-tcp/build/classes/java/main"

"$ROOT/gradlew" -p "$ROOT" :chapter03-tcp:classes -q

echo "=== Kernel buffer limits ==="
if [[ "$(uname)" == "Darwin" ]]; then
    sysctl kern.ipc.maxsockbuf net.inet.tcp.recvspace net.inet.tcp.sendspace
else
    sysctl net.core.rmem_max net.core.wmem_max net.ipv4.tcp_rmem net.ipv4.tcp_wmem
fi

echo
echo "=== SocketDefaults ==="
java -cp "$CLASSES" com.net.ch3.SocketDefaults
