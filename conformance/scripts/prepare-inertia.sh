#!/usr/bin/env bash
# Prepares a checkout of inertiajs/inertia for the conformance run: clone, install, build, browsers.
# INERTIA_CHECKOUT=<path> reuses an existing checkout instead of conformance/build/inertia.
# A checkout whose packages and test app are already built is left untouched; INERTIA_REBUILD=1 rebuilds it.
set -euo pipefail

tag="v3.11.0"
adapter="${PACKAGE:-react}"
conformance="$(cd "$(dirname "$0")/.." && pwd)"
checkout="${INERTIA_CHECKOUT:-$conformance/build/inertia}"

if [ ! -d "$checkout/.git" ]; then
  echo "Cloning inertiajs/inertia $tag into $checkout"
  git clone --quiet --depth 1 --branch "$tag" https://github.com/inertiajs/inertia "$checkout"
fi

checked_out="$(git -C "$checkout" describe --tags --exact-match 2>/dev/null || true)"
if [ "$checked_out" != "$tag" ]; then
  echo "$checkout is at '${checked_out:-an untagged commit}', expected $tag" >&2
  exit 1
fi

built() {
  [ -f "$checkout/packages/core/dist/index.js" ] &&
    [ -d "$checkout/packages/vite/dist" ] &&
    [ -d "$checkout/packages/$adapter/dist" ] &&
    [ -f "$checkout/packages/$adapter/test-app/dist/index.html" ]
}

if built && [ "${INERTIA_REBUILD:-}" != "1" ]; then
  echo "Inertia $tag in $checkout is already built (INERTIA_REBUILD=1 rebuilds it)"
else
  cd "$checkout"
  pnpm install --frozen-lockfile
  # The filtered recursive build fails with TS2307 '@inertiajs/core', so the packages are built in dependency order.
  for package in packages/core packages/vite "packages/$adapter" "packages/$adapter/test-app"; do
    echo "Building $package"
    (cd "$checkout/$package" && pnpm build)
  done
fi

cd "$checkout"
npx playwright install chromium
