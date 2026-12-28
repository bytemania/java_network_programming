#!/usr/bin/env bash
# Runs Shares (Listing ch8-shares): three ways to share 12 units of work among four clients,
# with the sum that was used and Jain's fairness index for each.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== Shares ==="
"$ROOT/gradlew" -p "$ROOT" :chapter08-fairness:run -q
