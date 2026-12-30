#!/usr/bin/env bash
# A hang that never ends: records HungShop of chapter 9 for 22 seconds, saves the recording with
# jcmd, and asks the four views and the thread dump inside it (Listings appjfr-never and
# appjfr-dump). Loopback only; about half a minute.
set -euo pipefail

source "$(dirname "$0")/jfr-demo-common.sh"

clean_java_bg -XX:StartFlightRecording -cp "$CH9" com.net.ch9.HungShop > "$DIR/shop.log" &
SHOP=$!
PIDS+=("$SHOP")
echo "Recording HungShop for 22 seconds..."
sleep 22

run "jcmd $SHOP JFR.check"
run "jcmd $SHOP JFR.dump filename=$DIR/hang.jfr"
run "jfr summary hang.jfr | head -20"
for view in contention-by-site socket-reads-by-host hot-methods native-methods; do
    run "jfr view $view hang.jfr"
done
run "jfr print --events jdk.ThreadDump hang.jfr > dumps.txt; grep -A12 'Found one' dumps.txt"
run "grep -c order-4 dumps.txt    # the virtual thread is nowhere"
