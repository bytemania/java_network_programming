# Shared by the Flight Recorder demos, which source it. A recording contains the environment
# variables of the program (Section app:jfr, "Security"), so the programs run with an almost empty
# environment, and everything is written into a temporary folder that is removed at the end.

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
CLASSES="$ROOT/appendix/build/classes/java/main"
CH9="$ROOT/chapter09-debugging/build/classes/java/main"
"$ROOT/gradlew" -p "$ROOT" :appendix:classes :chapter09-debugging:classes -q

DIR="$(mktemp -d)"
PIDS=()
cleanup() {
    if ((${#PIDS[@]})); then
        kill "${PIDS[@]}" 2>/dev/null || true
    fi
    rm -rf "$DIR"
}
trap cleanup EXIT

JAVA="$(command -v java)"

# clean_java args...: java with nothing but HOME and a short PATH in its environment.
clean_java() {
    env -i HOME=/tmp PATH=/usr/bin:/bin "$JAVA" "$@"
}

# The same for "&" only: exec, so that $! is the process of java, which kill and jcmd need.
clean_java_bg() {
    exec env -i HOME=/tmp PATH=/usr/bin:/bin "$JAVA" "$@"
}

# run command: shows the command, then runs it.
run() {
    echo
    echo "\$ $1"
    (cd "$DIR" && bash -c "$1" 2>&1) || true
}

# Starts the price server on port $1, once.
PRICES=""
start_prices() {
    if [[ -z "$PRICES" ]]; then
        clean_java_bg -cp "$CLASSES" com.net.appd.SlowPrices "$1" > "$DIR/prices.log" &
        PRICES=$!
        PIDS+=("$PRICES")
        sleep 1
        kill -0 "$PRICES" 2>/dev/null \
            || { cat "$DIR/prices.log" >&2; echo "Choose another port with PORT=..." >&2; exit 1; }
    fi
}

# Records MoodyShop and its price server into $DIR/moody.jfr (Listing appjfr-run), 12 seconds.
record_moody() {
    local port="${PORT:-7110}"
    start_prices "$port"
    echo "\$ java -XX:StartFlightRecording:filename=moody.jfr com.net.appd.MoodyShop $port"
    clean_java -XX:StartFlightRecording:filename="$DIR/moody.jfr" "$@" \
        -cp "$CLASSES" com.net.appd.MoodyShop "$port"
}
