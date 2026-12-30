#!/usr/bin/env bash
# Starts HungShop (Listing ch9-hungshop), takes three thread dumps five seconds apart (Listing
# ch9-dumptake), shows the shop's threads and the deadlock report of the first one, and then the
# virtual thread, which only Thread.dump_to_file shows (Listing ch9-dumpvirtual). The program is
# stopped at the end. DUMPS=dir keeps the dump files there. Loopback only.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
CLASSES="$ROOT/chapter09-debugging/build/classes/java/main"
"$ROOT/gradlew" -p "$ROOT" :chapter09-debugging:classes -q

TMP="$(mktemp -d)"
SHOP=""
cleanup() {
    if [[ -n "$SHOP" ]]; then
        kill "$SHOP" 2>/dev/null || true
    fi
    rm -rf "$TMP"
}
trap cleanup EXIT
DIR="${DUMPS:-$TMP}"
mkdir -p "$DIR"
DIR="$(cd "$DIR" && pwd)"    # jcmd writes relative to the directory of the program it asks

echo "\$ java com.net.ch9.HungShop &"
java -cp "$CLASSES" com.net.ch9.HungShop > "$TMP/shop.log" &
SHOP=$!
for _ in {1..50}; do
    grep -q '^process ' "$TMP/shop.log" && break
    sleep 0.1
done
cat "$TMP/shop.log"
sleep 1

for i in 1 2 3; do
    if ((i > 1)); then
        sleep 5
    fi
    echo "\$ jcmd $SHOP Thread.print > dump$i.txt"
    jcmd "$SHOP" Thread.print > "$DIR/dump$i.txt"
done

echo
echo "\$ grep -h '^\"report\"' dump1.txt dump2.txt dump3.txt"    # Listing ch9-dumpcpu
grep -h '^"report"' "$DIR"/dump{1,2,3}.txt
if [[ "$(uname)" == "Linux" ]] && command -v top >/dev/null; then
    echo "\$ top -H -b -n 1 -p $SHOP | sed -n '7,8p'"      # Listing ch9-dumptop
    top -H -b -n 1 -p "$SHOP" | sed -n '7,8p'
fi

echo
echo "=== dump1.txt: the threads of the shop ==="
awk -v RS= '/^"(main|order-[0-9]|refund|invoice|report|mailer)" #/ { print; print "" }' \
    "$DIR/dump1.txt"
echo "=== dump1.txt: the deadlock report ==="
sed -n '/^Found one Java-level deadlock/,$p' "$DIR/dump1.txt"

echo
echo "\$ jcmd $SHOP Thread.dump_to_file threads.txt"
jcmd "$SHOP" Thread.dump_to_file -overwrite "$DIR/threads.txt" > /dev/null
echo "\$ grep -A16 order-4 threads.txt"
grep -A16 order-4 "$DIR/threads.txt"
