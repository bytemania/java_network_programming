#!/usr/bin/env bash
# Which connections does this process have? (Listing ch9-ask-process): lsof on macOS, ss on
# Linux.
set -euo pipefail

PORT="${PORT:-7093}"
source "$(dirname "$0")/lazy-shop.sh"

start_shop_with_clients
if [[ "$OS" == "Darwin" ]]; then
    need lsof
    run "lsof -nP -a -p $SHOP -iTCP"
else
    need ss
    run "ss -tnp | grep pid=$SHOP,"
fi
