#!/usr/bin/env bash
# Shared by demo-socket-http-server.sh and demo-nio-http-server.sh (sourced, not run).
# Starts one server class on a loopback port with a small site, and talks to it with curl
# as in Listing apphttp-curl-output.
#   $1 = fully qualified server class   $2 = port
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
CLASSES="$ROOT/appendix/build/classes/java/main"
SERVER_CLASS="$1"
PORT="$2"
PID=""
WORK="$(mktemp -d)"

cleanup() {
    if [[ -n "$PID" ]]; then
        kill "$PID" 2>/dev/null || true
        wait "$PID" 2>/dev/null || true
    fi
    rm -rf "$WORK"
}
trap cleanup EXIT

command -v curl >/dev/null || { echo "curl is needed for this demo" >&2; exit 1; }

"$ROOT/gradlew" -p "$ROOT" :appendix:classes -q

mkdir -p "$WORK/www"
printf '<h1>Hello</h1>\n' > "$WORK/www/index.html"
printf 'outside the root\n' > "$WORK/secret.txt"
printf 'PASSWORD=x\n' > "$WORK/www/.env"

java -cp "$CLASSES" "$SERVER_CLASS" "$WORK/www" "$PORT" > "$WORK/server.log" 2>&1 &
PID=$!

for _ in $(seq 1 50); do
    if curl -s -o /dev/null "http://127.0.0.1:$PORT/"; then break; fi
    sleep 0.1
done

echo "=== two requests on one connection (selected lines) ==="
curl -sv "http://127.0.0.1:$PORT/" --next -sv -d hello "http://127.0.0.1:$PORT/echo" 2>&1 \
    | grep -E '^(\* Re-using|> (GET|POST)|< HTTP|< Content-(Type|Length)|<h1|hello)' || true
echo

echo "=== HEAD: the head of the page, no content ==="
curl -sI "http://127.0.0.1:$PORT/"
echo

echo "=== what is refused (path as sent, no normalisation by curl) ==="
for target in "/../secret.txt" "/%2e%2e/secret.txt" "//etc/passwd" "/.env" "/none"; do
    printf '%-22s -> ' "$target"
    curl -s --path-as-is -o /dev/null -w '%{http_code}\n' "http://127.0.0.1:$PORT$target"
done
printf '%-22s -> ' "DELETE /"
curl -s -X DELETE -o /dev/null -w '%{http_code}\n' "http://127.0.0.1:$PORT/"
printf '%-22s -> ' "chunked POST"
curl -s -H 'Transfer-Encoding: chunked' -d hello -o /dev/null -w '%{http_code}\n' "http://127.0.0.1:$PORT/echo"
printf '%-22s -> ' "body of 1 MB"
head -c 1000000 /dev/zero | curl -s --data-binary @- -o /dev/null -w '%{http_code}\n' "http://127.0.0.1:$PORT/echo" || true
