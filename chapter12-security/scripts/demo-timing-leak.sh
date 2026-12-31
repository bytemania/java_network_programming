#!/usr/bin/env bash
# Runs TimingLeak (Listing ch12-timingleak): two logins that both say "no"; one of them tells by
# its time whether the user exists. The times depend on the computer. No network.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== TimingLeak ==="
"$ROOT/gradlew" -p "$ROOT" :chapter12-security:run -q -PmainClass=com.net.ch12.TimingLeak
