#!/usr/bin/env bash
# Runs Watchdog (Listing appjfr-watchdog), which saves a recording when a request hangs, and prints
# the event that it wrote (appjfr-stuck). Loopback only.
set -euo pipefail

source "$(dirname "$0")/jfr-demo-common.sh"

echo "\$ java com.net.appd.Watchdog stuck.jfr"
clean_java -cp "$CLASSES" com.net.appd.Watchdog "$DIR/stuck.jfr"
run "jfr print --stack-depth 1 --events shop.Stuck stuck.jfr"
