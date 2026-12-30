#!/usr/bin/env bash
# The packet captures of Section ch9-capture: a healthy connection, a refused one, one without an
# answer, lost packets and a reader that does not read, each recorded with tcpdump and printed
# again. Capturing needs root, so everything runs in a throw-away Docker container, on its
# loopback. Needs Docker; the container downloads its tools. PCAPS=dir keeps the files there, for
# Wireshark. IMAGE=... changes the image. The book's slow reader is LazyShop; here it is nc with
# its output blocked, so that the container needs no Java.
set -euo pipefail

command -v docker >/dev/null || { echo "docker is needed" >&2; exit 1; }

TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
DIR="${PCAPS:-$TMP}"
mkdir -p "$DIR"
DIR="$(cd "$DIR" && pwd)"

docker run --rm -i --cap-add NET_ADMIN -v "$DIR:/pcaps" "${IMAGE:-ubuntu:26.04}" \
    bash -s <<'INSIDE'
set -euo pipefail
apt-get update -qq >/dev/null
DEBIAN_FRONTEND=noninteractive apt-get install -qq -y \
    tcpdump netcat-openbsd iptables xxd >/dev/null 2>&1
cd /pcaps

# Starts recording port $1 into the file $2. -Z root: tcpdump may write into the mounted folder.
record() {
    tcpdump -Z root -i lo -nn -U --immediate-mode -w "$2" "tcp port $1" 2>tcpdump.log &
    TCPDUMP=$!
    for _ in {1..50}; do
        grep -q 'listening on' tcpdump.log && return
        sleep 0.1
    done
    cat tcpdump.log >&2
    exit 1
}

stop_record() {
    sleep 0.5
    kill "$TCPDUMP"
    wait "$TCPDUMP" || true
    cat tcpdump.log
    rm tcpdump.log
}

show() {
    echo "\$ $1"
    bash -c "$1" 2>&1
    echo
}

echo "=== a healthy connection ==="
record 7070 shop.pcap
(sleep 1.5; echo 250) | nc -N -l 127.0.0.1 7070 > /dev/null &
sleep 0.5
(echo "price of tea"; sleep 2) | nc -N 127.0.0.1 7070
stop_record
show "tcpdump -nn -# -ttttt -r shop.pcap"
show "tcpdump -nn -t -X -c 1 -r shop.pcap 'tcp[tcpflags] & tcp-push != 0'"
show "xxd -l 128 shop.pcap"

echo "=== refused ==="
record 7071 refused.pcap
nc -z 127.0.0.1 7071 || true
stop_record
show "tcpdump -nn -# -ttttt -r refused.pcap"

echo "=== no answer ==="
iptables -A INPUT -p tcp --dport 7072 -j DROP    # tcpdump still sees what is dropped here
record 7072 silence.pcap
nc -z -w 8 127.0.0.1 7072 || true
stop_record
iptables -F
show "tcpdump -nn -# -ttttt -r silence.pcap"

echo "=== lost packets ==="
record 7073 lost.pcap
nc -l 127.0.0.1 7073 > /dev/null &
sleep 0.5
(sleep 1; echo "price of tea"; sleep 4) | nc -N 127.0.0.1 7073 &
CLIENT=$!
sleep 0.5
iptables -A INPUT -p tcp --dport 7073 -j DROP    # open, and now two seconds of loss
sleep 2
iptables -F
wait "$CLIENT" || true
stop_record
show "tcpdump -nn -# -ttttt -r lost.pcap"

echo "=== a reader that does not read ==="
record 7074 slow.pcap
nc -l 127.0.0.1 7074 < /dev/null | sleep 8 &
sleep 0.5
head -c 50000000 /dev/zero | timeout 5 nc 127.0.0.1 7074 > /dev/null || true
stop_record
show "tcpdump -nn -# -ttttt -r slow.pcap | tail -n 9"
INSIDE

if [[ -n "${PCAPS:-}" ]]; then
    echo "The captures are in $DIR"
fi
