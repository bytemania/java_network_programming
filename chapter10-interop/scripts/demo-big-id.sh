#!/usr/bin/env bash
# A large number in JSON, read by JavaScript and by Python (Listing ch10-bigid). 2 to the 53
# plus 1 is beyond what a JavaScript number holds exactly; sent as a text, it survives.
# Needs node and python3. No network.
set -euo pipefail

for tool in node python3; do
    command -v "$tool" >/dev/null || { echo "$tool is needed" >&2; exit 1; }
done

# run command: shows the command, then runs it.
run() {
    echo "\$ $1"
    bash -c "$1"
}

run "node -e 'console.log(JSON.parse(\"{\\\"id\\\":9007199254740993}\").id)'"
run "python3 -c 'import json; print(json.loads(\"{\\\"id\\\":9007199254740993}\")[\"id\"])'"
run "node -e 'console.log(JSON.parse(\"{\\\"id\\\":\\\"9007199254740993\\\"}\").id)'"
