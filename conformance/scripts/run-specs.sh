#!/usr/bin/env bash
# Runs the Playwright specs of inertiajs/inertia against the inertia-spring conformance server.
# Usage: scripts/run-specs.sh [spec files or Playwright arguments...], e.g. scripts/run-specs.sh links.spec.ts pages.spec.ts
# INERTIA_CHECKOUT=<path> reuses an existing checkout instead of conformance/build/inertia.
# SSR=true runs ssr.spec.ts against their SSR servers on 13714 and 13719 (React), as their own config does.
set -euo pipefail

conformance="$(cd "$(dirname "$0")/.." && pwd)"
repository="$(dirname "$conformance")"
export PACKAGE="${PACKAGE:-react}"
export INERTIA_CHECKOUT="${INERTIA_CHECKOUT:-$conformance/build/inertia}"
export CONFORMANCE_DIR="$conformance"

"$conformance/scripts/prepare-inertia.sh"
INERTIA_CHECKOUT="$(cd "$INERTIA_CHECKOUT" && pwd)"

(cd "$repository" && ./gradlew --quiet :conformance:installDist)

case "$PACKAGE" in
  vue3) ports="13715" ; ssr_auto_port=13718 ;;
  react) ports="13716" ; ssr_auto_port=13719 ;;
  svelte) ports="13717" ; ssr_auto_port=13720 ;;
  *) echo "Unknown PACKAGE '$PACKAGE', expected react, vue3 or svelte" >&2; exit 1 ;;
esac
if [ "${SSR:-}" = "true" ]; then
  ports="$ports 13714 $ssr_auto_port"
fi
for port in $ports; do
  if lsof -nP -iTCP:"$port" -sTCP:LISTEN >/dev/null 2>&1; then
    echo "Port $port is already in use; stop that server first, so the specs run against the servers this run starts" >&2
    exit 1
  fi
done

if [ "${SSR:-}" = "true" ]; then
  echo "Building the SSR bundles of the $PACKAGE test app"
  (cd "$INERTIA_CHECKOUT/packages/$PACKAGE/test-app" && pnpm --silent build:ssr && pnpm --silent build:ssr-auto)
fi

cp "$conformance/playwright.inertia-spring.config.ts" "$INERTIA_CHECKOUT/playwright.inertia-spring.config.ts"

cd "$INERTIA_CHECKOUT"
npx playwright test --config playwright.inertia-spring.config.ts --project=chromium "$@"
