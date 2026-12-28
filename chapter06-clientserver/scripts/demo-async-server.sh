#!/usr/bin/env bash
# Runs AsyncServer (Listing ch6-asyncserver): two event loops and four workers, one client that
# logs in and makes three calls, and a graceful stop. Takes a couple of seconds.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== AsyncServer ==="
"$ROOT/gradlew" -p "$ROOT" :chapter06-clientserver:run -q -PmainClass=com.net.ch6.AsyncServer
