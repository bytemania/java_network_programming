#!/usr/bin/env bash
# A password in a recording, and how to remove it (Listing appjfr-secret). The password is made
# up, and the program has no other environment variables than HOME, PATH and this one.
set -euo pipefail

source "$(dirname "$0")/jfr-demo-common.sh"

PORT="${PORT:-7111}"
start_prices "$PORT"
echo "Recording MoodyShop for 12 seconds..."
env -i HOME=/tmp PATH=/usr/bin:/bin SHOP_PASSWORD=not-a-real-one "$JAVA" \
    -XX:StartFlightRecording:filename="$DIR/moody.jfr" \
    -cp "$CLASSES" com.net.appd.MoodyShop "$PORT" > /dev/null

run "jfr view environment-variables moody.jfr"
run "jfr scrub --exclude-events InitialEnvironmentVariable,InitialSystemProperty,JVMInformation,SystemProcess moody.jfr clean.jfr"
run "grep -ac not-a-real-one moody.jfr"
run "grep -ac not-a-real-one clean.jfr"
