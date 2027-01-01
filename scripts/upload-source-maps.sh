#!/usr/bin/env bash
# Send the source maps of a production build to Bugsink, so error reports name our own files and
# lines, and then delete them from the build, so they are never public. Run it on the files that
# are about to ship: it writes an id into each script, which Bugsink uses to find the right map.
#
# A missing token or a Bugsink that is down only gives a warning; the release goes on. It fails
# when the folder does not exist, because source maps could then ship unnoticed.
#
# Usage: BUGSINK_AUTH_TOKEN=… scripts/upload-source-maps.sh <folder with the built scripts>
set -uo pipefail

dir=$1
if [ ! -d "$dir" ]; then
  echo "::error::No built scripts in $dir"
  exit 1
fi

if [ -z "${BUGSINK_AUTH_TOKEN:-}" ]; then
  echo "::warning::BUGSINK_AUTH_TOKEN is not set. Errors from this release will be hard to read in Bugsink. See Readable error reports in README.md."
# Bugsink has no organizations, but the command wants a name.
elif ! SENTRY_URL="${BUGSINK_URL:-https://curolia.bugsink.com}" \
  SENTRY_AUTH_TOKEN="$BUGSINK_AUTH_TOKEN" \
  SENTRY_CLI_NO_TELEMETRY=1 \
  timeout --kill-after=10 300 npx --no-install sentry sourcemap upload "$dir" \
  --org bugsinkhasnoorgs --project "${BUGSINK_PROJECT:-curoliacom}" --wait=120; then
  echo "::warning::The source maps did not reach Bugsink. Errors from this release will be hard to read there."
fi

find "$dir" -name '*.map' -delete || exit 1
