#!/usr/bin/env bash
# What does TCP think of the network? (Listing ch9-ask-tcp): ss -ti on a healthy connection, then
# on one that loses 20 % of its packets. Only Linux answers this, and netem changes the network
# of the whole machine, so everything runs in a throw-away Docker container, on its loopback.
# Needs Docker; the container downloads iproute2 and netcat. IMAGE=... changes the image.
set -euo pipefail

command -v docker >/dev/null || { echo "docker is needed" >&2; exit 1; }

docker run --rm -i --cap-add NET_ADMIN "${IMAGE:-ubuntu:26.04}" bash -s <<'INSIDE'
set -euo pipefail
apt-get update -qq >/dev/null
DEBIAN_FRONTEND=noninteractive apt-get install -qq -y iproute2 netcat-openbsd >/dev/null 2>&1

# One sender and one reader on port $1; after $2 seconds, the side of the sender.
measure() {
    nc -l 127.0.0.1 "$1" > /dev/null &
    local reader=$!
    sleep 0.5
    nc 127.0.0.1 "$1" < /dev/zero &
    local sender=$!
    sleep "$2"
    echo "\$ ss -ti 'dport = :$1'"
    ss -ti "dport = :$1"
    kill "$sender" "$reader" 2>/dev/null || true
}

echo "=== healthy network ==="
measure 7070 2
echo
echo "=== tc qdisc add dev lo root netem loss 20% ==="
tc qdisc add dev lo root netem loss 20%
measure 7071 4
INSIDE
