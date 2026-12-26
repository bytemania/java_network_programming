#!/usr/bin/env bash
# Runs LoginServer (Listing ch5-login): Argon2id on the event loop versus on two workers.
# Bouncy Castle is on the Gradle runtime classpath, so the class runs through the run task.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== LoginServer ==="
"$ROOT/gradlew" -p "$ROOT" :chapter05-nio:run -q -PmainClass=com.net.ch5.LoginServer
