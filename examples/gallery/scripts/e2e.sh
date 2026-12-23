#!/usr/bin/env bash
# Starts the gallery with start.sh, runs the browser tests against it and stops it again.
set -euo pipefail

gallery="$(cd "$(dirname "$0")/.." && pwd)"

set -m
"$gallery/scripts/start.sh" &
servers=$!
trap 'kill -- "-$servers" 2>/dev/null || true' EXIT

for _ in $(seq 240); do
  curl -s -o /dev/null http://localhost:13714/health && curl -s -o /dev/null http://localhost:8080/ && break
  kill -0 "$servers" 2>/dev/null || exit 1
  sleep 0.5
done

cd "$gallery/frontend"
npx playwright install chromium
npx playwright test "$@"
