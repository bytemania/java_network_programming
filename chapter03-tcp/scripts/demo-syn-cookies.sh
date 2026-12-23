#!/usr/bin/env bash
# Runs SynCookies (Listing ch3-cookies) and shows whether this kernel uses SYN cookies.
# Bouncy Castle is on the Gradle runtime classpath, so the class runs through the run task.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== Kernel SYN cookie setting ==="
if [[ "$(uname)" == "Darwin" ]]; then
    sysctl net.inet.tcp.syncookie
else
    sysctl net.ipv4.tcp_syncookies
fi

echo
echo "=== SynCookies ==="
"$ROOT/gradlew" -p "$ROOT" :chapter03-tcp:run -q -PmainClass=com.net.ch3.SynCookies
