#!/usr/bin/env bash
# Saves the screenshots that android-smoke.sh printed into a log of the Android check.
#
#   gh api repos/<owner>/<repo>/actions/jobs/<job id>/logs | apps/mobile/scripts/android-log-pictures.sh [directory]
set -euo pipefail

out=${1:-android-pictures}
mkdir -p "$out"
grep -o 'PICTURE [^ ]* [A-Za-z0-9+/=]*' | while read -r _ name data; do
  echo "$data" | base64 -d > "$out/$name.jpg"
  echo "$out/$name.jpg"
done
