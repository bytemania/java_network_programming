#!/usr/bin/env bash
# Appendix A (Setting Up the Environment): checks Java, Bouncy Castle and the command-line tools
# that the book uses (Listings app-java, app-deps and Table ch1-tools). Only reports; changes nothing.
set -uo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
missing=0

echo "=== Java (Listing app-java) ==="
if command -v java >/dev/null; then
    java -version 2>&1
    major="$(java -version 2>&1 | sed -n '1s/.*version "\([0-9]*\).*/\1/p')"
    if [[ -n "$major" && "$major" -ge 25 ]]; then
        echo "-> Java $major: OK (the examples need 25 or later)"
    else
        echo "-> Java ${major:-unknown}: the examples need 25 or later"; missing=1
    fi
else
    echo "-> java not found"; missing=1
fi

echo
echo "=== Bouncy Castle (Listing app-deps) ==="
bc="$(sed -n 's/^bouncycastle *= *"\(.*\)"/\1/p' "$ROOT/gradle/libs.versions.toml")"
echo "version declared in gradle/libs.versions.toml: ${bc:-not found}"
echo "modules used in this volume: bcprov, bcutil, bctls"

echo
echo "=== Command-line tools (Table ch1-tools) ==="
check() {
    local tool="$1" what="$2"
    if command -v "$tool" >/dev/null; then
        printf '%-10s found    %s\n' "$tool" "$what"
    else
        printf '%-10s MISSING  %s\n' "$tool" "$what"; missing=1
    fi
}
check nc "open a TCP connection by hand"
if [[ "$(uname)" == "Darwin" ]]; then
    check netstat "list sockets and their states: netstat -an -p tcp"
else
    check ss "list sockets and their states: ss -tan"
fi
check lsof "sockets of a process: lsof -i -n -P"
check tcpdump "capture packets (needs sudo)"
check tshark "read captures (part of Wireshark)"
check jcmd "JVM diagnostics (in the JDK)"
check jfr "JVM flight recorder (in the JDK)"
check curl "used by the HTTP demos of Appendix B"

echo
if [[ "$missing" -eq 0 ]]; then
    echo "Everything the book uses is available."
else
    echo "Something is missing: see Appendix A for how to install it."
fi
exit 0
