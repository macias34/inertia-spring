#!/usr/bin/env bash
# Builds the gallery and runs it at http://localhost:8080, with a Node server for the first HTML. Ctrl+C stops both.
set -euo pipefail

gallery="$(cd "$(dirname "$0")/.." && pwd)"
repository="$(cd "$gallery/../.." && pwd)"

for port in 8080 13714; do
  if lsof -nP -iTCP:"$port" -sTCP:LISTEN >/dev/null 2>&1; then
    echo "Port $port is already in use; stop that server first" >&2
    exit 1
  fi
done

cd "$gallery/frontend"
npm ci --no-audit --no-fund
npm run build
npm run build:ssr

node dist-ssr/ssr.js &
node_server=$!
trap 'kill "$node_server" 2>/dev/null || true' EXIT

cd "$repository"
INERTIA_SSR=true ./gradlew :examples:gallery:bootRun
