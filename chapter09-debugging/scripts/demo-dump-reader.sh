#!/usr/bin/env bash
# Takes fresh thread dumps of HungShop (with demo-hung-shop.sh) and lets DumpReader (Listing
# ch9-dumpreader) read the first and the third. Loopback only; takes about 15 seconds.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
CLASSES="$ROOT/chapter09-debugging/build/classes/java/main"

DIR="$(mktemp -d)"
trap 'rm -rf "$DIR"' EXIT

echo "Taking three dumps of HungShop..."
DUMPS="$DIR" "$ROOT/chapter09-debugging/scripts/demo-hung-shop.sh" > /dev/null

echo "\$ java com.net.ch9.DumpReader dump1.txt dump3.txt"
java -cp "$CLASSES" com.net.ch9.DumpReader "$DIR/dump1.txt" "$DIR/dump3.txt"
