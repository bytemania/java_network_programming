#!/usr/bin/env bash
# Runs OneGreedy (Listing ch8-onegreedy): one client sends 500 requests at once, then nine
# others send one each; with one line for all and with a line for each (FairQueue), once with
# 1000 and once with 100 places in a line.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== OneGreedy ==="
"$ROOT/gradlew" -p "$ROOT" :chapter08-fairness:run -q -PmainClass=com.net.ch8.OneGreedy
