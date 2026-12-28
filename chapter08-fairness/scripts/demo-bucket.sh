#!/usr/bin/env bash
# Runs BucketDemo (Listings ch8-tokenbucket, ch8-bucketdemo): bursts and a steady flow against a
# token bucket with 10 tokens per second and room for 5. The clock is simulated.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== BucketDemo ==="
"$ROOT/gradlew" -p "$ROOT" :chapter08-fairness:run -q -PmainClass=com.net.ch8.BucketDemo
