#!/usr/bin/env bash
# Runs every demo script, one after the other, and fails if one of them fails or hangs.
# Usage: .github/scripts/run-demos.sh [log folder]
# SKIP holds the names of demos to leave out; by default those that need Docker.
set -uo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
LOGS="${1:-$ROOT/build/demo-logs}"
LIMIT="${DEMO_TIMEOUT:-300}"
SKIP="${SKIP-demo-ask-tcp.sh demo-capture.sh}"
mkdir -p "$LOGS"
failed=()

# macOS has no "timeout": run the demo in its own process group, and end the group when late
with_limit() {
    perl -e '
        my $limit = shift;
        my $pid = fork() // die "fork: $!";
        if ($pid == 0) { setpgrp(0, 0); exec @ARGV or die "exec: $!"; }
        $SIG{ALRM} = sub { kill "KILL", -$pid; waitpid $pid, 0; print STDERR "too slow\n"; exit 124 };
        alarm $limit;
        waitpid $pid, 0;
        exit($? >> 8 || ($? ? 1 : 0));
    ' "$LIMIT" "$1"
}

for script in "$ROOT"/*/scripts/demo-*.sh; do
    name="${script#"$ROOT"/}"
    if [[ " $SKIP " == *" ${script##*/} "* ]]; then
        echo "skipped $name"
        continue
    fi
    log="$LOGS/$(echo "$name" | tr '/' '_').log"
    start=$SECONDS
    with_limit "$script" </dev/null >"$log" 2>&1
    code=$?
    echo "$code $((SECONDS - start))s $name"
    if [ "$code" -ne 0 ]; then
        failed+=("$name")
        echo "::group::last lines of $name"
        tail -30 "$log"
        echo "::endgroup::"
    fi
done

echo "failed: ${#failed[@]} ${failed[*]-}"
[ "${#failed[@]}" -eq 0 ]
