# Shared by the demo-ask-*.sh scripts, which source it: starts LazyShop (Listing ch9-lazyshop)
# and its nc clients, and stops them at the end. macOS and Linux; loopback only.
# PORT=... changes the port (the book uses 7070); NO_BUILD=1 uses the classes already built.

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
CLASSES="$ROOT/chapter09-debugging/build/classes/java/main"
PORT="${PORT:-7097}"
OS="$(uname)"
PIDS=()
LOG=""

cleanup() {
    if ((${#PIDS[@]})); then
        kill "${PIDS[@]}" 2>/dev/null || true
        wait "${PIDS[0]}" 2>/dev/null || true    # the server: its port is free afterwards
    fi
    if [[ -n "$LOG" ]]; then
        rm -f "$LOG"
    fi
}
trap cleanup EXIT

# need tool...: stops with a message if a tool is missing.
need() {
    local tool
    for tool in "$@"; do
        command -v "$tool" >/dev/null || { echo "$tool is needed" >&2; exit 1; }
    done
}

# run command: shows the command, then runs it. A command may fail; that can be the answer.
run() {
    echo
    echo "\$ $1"
    bash -c "$1" 2>&1 || true
}

# Starts the server and sets SHOP to its process id.
start_shop() {
    need java nc
    if nc -z 127.0.0.1 "$PORT" 2>/dev/null; then
        echo "Port $PORT is in use; choose another one with PORT=..." >&2
        exit 1
    fi
    if [[ -z "${NO_BUILD:-}" ]]; then
        "$ROOT/gradlew" -p "$ROOT" :chapter09-debugging:classes -q
    fi
    LOG="$(mktemp)"
    java -cp "$CLASSES" com.net.ch9.LazyShop "$PORT" > "$LOG" 2>&1 &
    SHOP=$!
    PIDS+=("$SHOP")
    local i
    for i in {1..50}; do
        if grep -q '^process ' "$LOG"; then
            echo "\$ java com.net.ch9.LazyShop $PORT &"
            cat "$LOG"
            return
        fi
        sleep 0.1
    done
    cat "$LOG" >&2
    exit 1
}

# Client 1 says nothing; client 2 sends 1000 bytes that nobody reads.
start_two_clients() {
    echo "\$ sleep 10 | nc 127.0.0.1 $PORT &"
    sleep 10 | nc 127.0.0.1 "$PORT" &
    PIDS+=($!)
    echo "\$ (head -c 1000 /dev/zero; sleep 10) | nc 127.0.0.1 $PORT &"
    (head -c 1000 /dev/zero; sleep 10) | nc 127.0.0.1 "$PORT" &
    PIDS+=($!)
    sleep 0.5
}

# The server with all three clients; the third one has already gone.
start_shop_with_clients() {
    start_shop
    start_two_clients
    nc -z 127.0.0.1 "$PORT" >/dev/null 2>&1
    sleep 0.5
}
