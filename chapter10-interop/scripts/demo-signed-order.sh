#!/usr/bin/env bash
# SignedOrder signs a DER order with Bouncy Castle, and OpenSSL reads it and checks the
# signature (Listing ch10-openssl). Needs OpenSSL 3 or later (OPENSSL=...). No network.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
if [[ -z "${OPENSSL:-}" ]]; then
    OPENSSL=openssl
    for path in /opt/homebrew/opt/openssl@4/bin/openssl /opt/homebrew/opt/openssl/bin/openssl; do
        if [[ -x "$path" ]]; then OPENSSL="$path"; break; fi
    done
fi
command -v "$OPENSSL" >/dev/null || { echo "openssl is needed" >&2; exit 1; }

DIR="$(mktemp -d)"
trap 'rm -rf "$DIR"' EXIT

echo "\$ java com.net.ch10.SignedOrder ."
"$ROOT/gradlew" -p "$ROOT" :chapter10-interop:run -q \
    -PmainClass=com.net.ch10.SignedOrder --args="$DIR" 2>/dev/null
cd "$DIR"

"$OPENSSL" version
echo "\$ openssl asn1parse -inform DER -in order.der"
"$OPENSSL" asn1parse -inform DER -in order.der

verify() {
    echo "\$ openssl pkeyutl -verify -pubin -inkey shop.pub -rawin -in $1 -sigfile order.sig"
    "$OPENSSL" pkeyutl -verify -pubin -inkey shop.pub -rawin -in "$1" -sigfile order.sig
}

verify order.der
echo "\$ LC_ALL=C sed 's/Earl/Eagl/' order.der > other.der"
LC_ALL=C sed 's/Earl/Eagl/' order.der > other.der
if verify other.der; then
    echo "a changed order was accepted" >&2
    exit 1
fi
