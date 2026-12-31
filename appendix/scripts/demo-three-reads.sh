#!/usr/bin/env bash
# Records ThreeReads: a read that gets an answer, one that times out and one whose socket is
# closed. Only the first one is in the list of HangReport, because the other two ended with an
# error; the errors are counted by jfr view. Loopback only; a few seconds.
set -euo pipefail

source "$(dirname "$0")/jfr-demo-common.sh"

echo "\$ java -XX:StartFlightRecording:filename=three.jfr com.net.appd.ThreeReads"
clean_java -XX:StartFlightRecording:filename="$DIR/three.jfr" -cp "$CLASSES" \
    com.net.appd.ThreeReads
run "java -cp '$CLASSES' com.net.appd.HangReport three.jfr"
run "jfr view exception-by-type three.jfr"
