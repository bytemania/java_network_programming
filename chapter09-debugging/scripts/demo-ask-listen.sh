#!/usr/bin/env bash
# Who listens on this port? (Listing ch9-ask-listen): lsof on macOS, ss on Linux.
set -euo pipefail

PORT="${PORT:-7092}"
source "$(dirname "$0")/lazy-shop.sh"

start_shop
if [[ "$OS" == "Darwin" ]]; then
    need lsof
    run "lsof -nP -iTCP:$PORT -sTCP:LISTEN"
else
    need ss
    run "ss -tlnp 'sport = :$PORT'"
fi
