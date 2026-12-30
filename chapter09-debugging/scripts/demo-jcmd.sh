#!/usr/bin/env bash
# The questions for a running JVM (Table ch9-jcmd), asked of HungShop (Listing ch9-hungshop):
# jcmd, Thread.print, the JSON dump with the virtual threads, and a Flight Recorder recording.
# Also the two other ways to get a dump, jstack and kill -3. Loopback only; about 15 seconds.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
CLASSES="$ROOT/chapter09-debugging/build/classes/java/main"
"$ROOT/gradlew" -p "$ROOT" :chapter09-debugging:classes -q

DIR="$(mktemp -d)"
SHOP=""
cleanup() {
    if [[ -n "$SHOP" ]]; then
        kill "$SHOP" 2>/dev/null || true
    fi
    rm -rf "$DIR"
}
trap cleanup EXIT

java -cp "$CLASSES" com.net.ch9.HungShop > "$DIR/shop.log" &
SHOP=$!
for _ in {1..50}; do
    grep -q '^process ' "$DIR/shop.log" && break
    sleep 0.1
done
sleep 1

echo "\$ jcmd    # the line of the shop"
jcmd | grep "^$SHOP "

echo
echo "\$ jcmd $SHOP Thread.print | grep '^\"order-'    # no order-4: it is virtual"
jcmd "$SHOP" Thread.print | grep '^"order-'

echo
echo "\$ jcmd $SHOP Thread.dump_to_file -format=json threads.json"
jcmd "$SHOP" Thread.dump_to_file -format=json "$DIR/threads.json" > /dev/null
echo "\$ grep '\"order-' threads.json"
grep '"order-' "$DIR/threads.json"

echo
echo "\$ jstack $SHOP | grep '^\"order-'"
jstack "$SHOP" | grep '^"order-'

echo
echo "\$ kill -3 $SHOP    # the dump goes to the output of the program"
kill -3 "$SHOP"
sleep 1
grep -A1 '^Found one Java-level deadlock' "$DIR/shop.log"

echo
echo "\$ jcmd $SHOP JFR.start duration=10s filename=shop.jfr"
jcmd "$SHOP" JFR.start duration=10s filename="$DIR/shop.jfr"
sleep 12    # the file is written when the recording ends
echo "\$ jfr view latencies-by-type shop.jfr"
jfr view latencies-by-type "$DIR/shop.jfr"
