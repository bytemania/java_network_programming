#!/usr/bin/env bash
# Runs ClientKey (Listing ch8-clientkey): the name of the waiting line for a client that has not
# logged in: the whole IPv4 address, or the first 64 bits of an IPv6 address.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== ClientKey ==="
"$ROOT/gradlew" -p "$ROOT" :chapter08-fairness:run -q -PmainClass=com.net.ch8.ClientKey
