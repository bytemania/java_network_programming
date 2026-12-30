#!/usr/bin/env bash
# How full are the queues? (Listing ch9-ask-queues): netstat on macOS, ss on Linux.
set -euo pipefail

PORT="${PORT:-7094}"
source "$(dirname "$0")/lazy-shop.sh"

start_shop_with_clients
if [[ "$OS" == "Darwin" ]]; then
    need netstat
    run "netstat -an -p tcp | grep '\\.$PORT '"
else
    need ss
    run "ss -tn"
fi
