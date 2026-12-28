#!/usr/bin/env bash
# Runs PuzzleDemo (Listings ch8-puzzle, ch8-puzzledemo): puzzles of 8 to 20 bits, what they cost
# the client and the server, and whether an answer is good for another connection or minute.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== PuzzleDemo ==="
"$ROOT/gradlew" -p "$ROOT" :chapter08-fairness:run -q -PmainClass=com.net.ch8.PuzzleDemo
