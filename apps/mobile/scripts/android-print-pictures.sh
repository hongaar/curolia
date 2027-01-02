#!/usr/bin/env bash
# Prints a small copy of every screenshot android-smoke.sh saved, as text. Agents can read a
# run's log but not its downloads; apps/mobile/scripts/android-log-pictures.sh saves the copies
# as files again. The check runs this in a step of its own, and each picture is a folded group
# there, so that the log of the journey itself stays readable for people.
#
#   apps/mobile/scripts/android-print-pictures.sh <directory> [whole]
#
# With "whole" the pictures keep their size, in lines of a length a log can hold.
set -euo pipefail

dir=${1:?The directory with the screenshots is missing.}
if ! command -v convert > /dev/null; then
  echo "No pictures in the log: ImageMagick's convert is not installed."
  exit 0
fi
shopt -s nullglob
for picture in "$dir"/*.png; do
  name=$(basename "$picture" .png)
  echo "::group::$name"
  if [ "${2:-}" = "whole" ]; then
    convert "$picture" -quality 93 jpg:- | base64 -w 60000 | sed "s/^/PICTUREPART $name /"
  else
    echo "PICTURE $name $(convert "$picture" -resize 360x -quality 60 jpg:- | base64 -w 0)"
  fi
  echo "::endgroup::"
done
