#!/usr/bin/env bash
# A hang that ends: records MoodyShop, then reads the recording with jfr view, jfr print and
# HangReport (Listings appjfr-views, appjfr-event, appjfr-report), and measures one method
# (appjfr-timing). Loopback only; about half a minute.
set -euo pipefail

source "$(dirname "$0")/jfr-demo-common.sh"

record_moody
run "jfr view latencies-by-type moody.jfr"
run "jfr view contention-by-site moody.jfr"
run "jfr print --stack-depth 4 --events jdk.JavaMonitorEnter moody.jfr | head -15"
run "java -cp '$CLASSES' com.net.appd.HangReport moody.jfr"

echo
echo "=== the same shop with method timing ==="
record_moody "-XX:StartFlightRecording:filename=$DIR/t.jfr,method-timing=com.net.appd.MoodyShop::sell" \
    > /dev/null
run "jfr view method-timing t.jfr"
