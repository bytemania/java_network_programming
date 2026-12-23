#!/usr/bin/env bash
# Runs KeepAliveHeartbeat (Listing ch3-keepalive) and shows the kernel's keep-alive defaults.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
CLASSES="$ROOT/chapter03-tcp/build/classes/java/main"

"$ROOT/gradlew" -p "$ROOT" :chapter03-tcp:classes -q

echo "=== Kernel keep-alive defaults ==="
if [[ "$(uname)" == "Darwin" ]]; then
    sysctl net.inet.tcp.keepidle net.inet.tcp.keepintvl net.inet.tcp.keepcnt
else
    sysctl net.ipv4.tcp_keepalive_time net.ipv4.tcp_keepalive_intvl net.ipv4.tcp_keepalive_probes
fi

echo
echo "=== KeepAliveHeartbeat ==="
java -cp "$CLASSES" com.net.ch3.KeepAliveHeartbeat
