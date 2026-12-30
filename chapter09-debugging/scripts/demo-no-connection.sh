#!/usr/bin/env bash
# Runs NoConnection (Listing ch9-noconnection): five ways to fail before there is a connection.
# Loopback only, apart from asking the name service for server.invalid, which never exists.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== NoConnection ==="
"$ROOT/gradlew" -p "$ROOT" :chapter09-debugging:run -q
