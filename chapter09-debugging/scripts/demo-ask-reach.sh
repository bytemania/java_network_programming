#!/usr/bin/env bash
# Can I reach the port at all? (Listing ch9-ask-reach): nc -vz on a port with a server and
# on one without.
set -euo pipefail

PORT="${PORT:-7090}"
source "$(dirname "$0")/lazy-shop.sh"

start_shop
start_two_clients
run "nc -vz 127.0.0.1 $PORT"
run "nc -vz 127.0.0.1 $((PORT + 1))"
