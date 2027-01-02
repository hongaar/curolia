#!/usr/bin/env bash
# Saves the screenshots that android-smoke.sh or android-store-shots.sh printed into a log.
#
#   gh api repos/<owner>/<repo>/actions/jobs/<job id>/logs | apps/mobile/scripts/android-log-pictures.sh [directory]
set -euo pipefail

out=${1:-android-pictures}
mkdir -p "$out"
log=$(mktemp)
cat > "$log"
{ grep -o 'PICTURE [^ ]* [A-Za-z0-9+/=]*' "$log" || true; } | while read -r _ name data; do
  echo "$data" | base64 -d > "$out/$name.jpg"
  echo "$out/$name.jpg"
done
# Whole pictures come in parts, one line each.
{ grep -o 'PICTUREPART [^ ]* [A-Za-z0-9+/=]*' "$log" || true; } | cut -d ' ' -f 2 | sort -u | while read -r name; do
  grep -o "PICTUREPART $name [A-Za-z0-9+/=]*" "$log" | cut -d ' ' -f 3 | base64 -d > "$out/$name.jpg"
  echo "$out/$name.jpg"
done
rm -f "$log"
