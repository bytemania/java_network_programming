#!/usr/bin/env bash
# Compiles and runs src/main/c/padding.c (Listing ch10-padding): the gaps in a C struct, and the
# same fields written by hand. Then the same trap in Python's struct module. The sizes depend on
# the compiler and the processor. Needs a C compiler (CC=...) and python3. No network.
set -euo pipefail

MODULE="$(cd "$(dirname "$0")/.." && pwd)"
CC="${CC:-cc}"
for tool in "$CC" python3; do
    command -v "$tool" >/dev/null || { echo "$tool is needed" >&2; exit 1; }
done

DIR="$(mktemp -d)"
trap 'rm -rf "$DIR"' EXIT

echo "\$ $CC -o padding padding.c && ./padding"
"$CC" -Wall -Wextra -o "$DIR/padding" "$MODULE/src/main/c/padding.c"
"$DIR/padding"

echo
echo "\$ python3 -c 'import struct; print(struct.calcsize(\"BIH\"), struct.calcsize(\">BIH\"))'"
python3 -c 'import struct; print(struct.calcsize("BIH"), struct.calcsize(">BIH"))'
