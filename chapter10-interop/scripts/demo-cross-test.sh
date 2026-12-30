#!/usr/bin/env bash
# Runs CrossTest (Listing ch10-crosstest) against peers/echo.py, once correct and once with the
# wrong sign (Listing ch10-crosstest-output). Needs python3. No network.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
command -v python3 >/dev/null || { echo "python3 is needed" >&2; exit 1; }
export PYTHONDONTWRITEBYTECODE=1

cross() {
    echo "\$ java com.net.ch10.CrossTest $*"
    "$ROOT/gradlew" -p "$ROOT" :chapter10-interop:run -q \
        -PmainClass=com.net.ch10.CrossTest ${1:+--args="$*"}
}

cross
cross signed
