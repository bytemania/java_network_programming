#!/usr/bin/env bash
# Runs SocketHttpServer (Listing apphttp-sockets) and talks to it with curl.
# Usage: demo-socket-http-server.sh [port]   (default 8081)
set -euo pipefail
HERE="$(cd "$(dirname "$0")" && pwd)"
echo "=== SocketHttpServer ==="
source "$HERE/http-demo-common.sh" com.net.appb.SocketHttpServer "${1:-8081}"
