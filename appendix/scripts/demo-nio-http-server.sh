#!/usr/bin/env bash
# Runs NioHttpServer (Listing apphttp-nio) and talks to it with curl (Listing apphttp-curl-output).
# Usage: demo-nio-http-server.sh [port]   (default 8080)
set -euo pipefail
HERE="$(cd "$(dirname "$0")" && pwd)"
echo "=== NioHttpServer ==="
source "$HERE/http-demo-common.sh" com.net.appb.NioHttpServer "${1:-8080}"
