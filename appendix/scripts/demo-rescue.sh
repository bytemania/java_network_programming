#!/usr/bin/env bash
# A killed program: records HungShop with its repository in box, kills it with kill -9, shows that
# jfr cannot read what is left, and rescues the last thread dump with Rescue (Listings
# appjfr-rescue-output and appjfr-rescue). Loopback only; about half a minute.
set -euo pipefail

source "$(dirname "$0")/jfr-demo-common.sh"

clean_java_bg -XX:StartFlightRecording:thread-dump=10s,maxage=1h \
    -XX:FlightRecorderOptions:repository="$DIR/box" -cp "$CH9" com.net.ch9.HungShop \
    > "$DIR/shop.log" &
SHOP=$!
PIDS+=("$SHOP")
echo "Recording HungShop for 22 seconds..."
sleep 22
echo "\$ kill -9 $SHOP"
kill -9 "$SHOP"
wait "$SHOP" 2>/dev/null || true

run "find box -name '*.jfr'"
run "jfr summary box/*/*.jfr"
run "java -cp '$CLASSES' com.net.appd.Rescue box/*/ last.txt"
run "grep 'Found' last.txt"
