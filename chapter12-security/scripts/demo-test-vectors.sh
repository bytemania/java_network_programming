#!/usr/bin/env bash
# Runs TestVectors (Listing ch12-vectors): the examples of RFC 7748 (X25519), RFC 5869 (HKDF)
# and RFC 8439 (ChaCha20-Poly1305), calculated again. No network.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== TestVectors ==="
"$ROOT/gradlew" -p "$ROOT" :chapter12-security:run -q -PmainClass=com.net.ch12.TestVectors
