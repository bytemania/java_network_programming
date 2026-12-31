#!/usr/bin/env bash
# Runs FileTransfer (Listing ch12-filetransfer): a file of 1,000,000 bytes through the channel,
# once complete and once with a cut line. The files go to a temporary folder, which is removed
# afterwards. Loopback only.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
WORK="$(mktemp -d)"
trap 'rm -rf "$WORK"' EXIT

echo "=== FileTransfer ==="
"$ROOT/gradlew" -p "$ROOT" :chapter12-security:run -q -PmainClass=com.net.ch12.FileTransfer \
    -Ptmpdir="$WORK"
