#!/usr/bin/env bash
# How many are there in each state? (Listing ch9-ask-states). The Linux command counts the
# whole machine.
set -euo pipefail

PORT="${PORT:-7095}"
source "$(dirname "$0")/lazy-shop.sh"

start_shop_with_clients
if [[ "$OS" == "Darwin" ]]; then
    need netstat
    run "netstat -an -p tcp | grep '\\.$PORT ' | awk '{print \$6}' | sort | uniq -c"
else
    need ss
    run "ss -tan | awk 'NR>1{print \$1}' | sort | uniq -c"
fi
