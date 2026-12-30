#!/usr/bin/env bash
# Runs NumberText (Listing ch10-numbertext), then asks Python's int and JavaScript's Number the
# same ten texts (Table ch10-numbertext). Needs python3 and node. No network.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
for tool in python3 node; do
    command -v "$tool" >/dev/null || { echo "$tool is needed" >&2; exit 1; }
done

echo "=== NumberText: Java, and the strict pattern ==="
"$ROOT/gradlew" -p "$ROOT" :chapter10-interop:run -q -PmainClass=com.net.ch10.NumberText

echo
echo "=== Python: int(text) ==="
python3 - <<'PY'
for t in ["5", "05", "+5", " 5", "\u0665", "1_000", "0x10", "1e3", "", "4294967296"]:
    try:
        answer = int(t)
    except ValueError:
        answer = "error"
    print(f"{ascii(t):<14} {answer}")
PY

echo
echo "=== JavaScript: Number(text) ==="
node <<'JS'
for (const t of ["5", "05", "+5", " 5", "\u0665", "1_000", "0x10", "1e3", "", "4294967296"]) {
    const shown = JSON.stringify(t).replace("\u0665", "\\u0665");
    console.log(`${shown.padEnd(14)} ${Number(t)}`);
}
JS
