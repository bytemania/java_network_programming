#!/usr/bin/env bash
# Protocol Buffers: ProtoBytes writes an order by hand, protoc and Python read it (Listing
# ch10-protosession), then ProtoOrder shows what the generated Java classes accept.
# protoc (PROTOC=...) and the Python package protobuf are used if installed; their versions
# must fit each other. No network.
set -euo pipefail

MODULE="$(cd "$(dirname "$0")/.." && pwd)"
ROOT="$(cd "$MODULE/.." && pwd)"
PROTOC="${PROTOC:-protoc}"
export PYTHONDONTWRITEBYTECODE=1

DIR="$(mktemp -d)"
trap 'rm -rf "$DIR"' EXIT

gradle_run() {
    "$ROOT/gradlew" -p "$ROOT" :chapter10-interop:run -q -PmainClass="com.net.ch10.$1" "${@:2}"
}

echo "=== ProtoBytes ==="
gradle_run ProtoBytes --args="$DIR" 2>/dev/null

if command -v "$PROTOC" >/dev/null; then
    PROTOS="$MODULE/src/main/proto"
    cd "$DIR"
    echo
    echo "\$ protoc --version"
    "$PROTOC" --version
    echo "\$ protoc --decode_raw < order.bin"
    "$PROTOC" --decode_raw < order.bin
    echo "\$ protoc --decode=TeaOrder order.proto < order.bin"
    "$PROTOC" -I "$PROTOS" --decode=TeaOrder order.proto < order.bin
    "$PROTOC" -I "$PROTOS" --python_out="$DIR" order.proto
    echo "\$ python3 read_order.py < order.bin"
    PYTHONPATH="$DIR" python3 "$MODULE/peers/read_order.py" < order.bin \
        || echo "skipped: python3 needs the package protobuf, in a version that fits protoc"
else
    echo "protoc is not installed: its commands are skipped"
fi

echo
echo "=== ProtoOrder ==="
gradle_run ProtoOrder
