#!/usr/bin/env bash
# Takes the screenshots for the store listing on the connected emulator: signs in to a new account
# with an example map (android-store-seed.py) and saves a picture of each screen the listing shows.
# Only for builds that use the staging database: every run leaves an account behind.
#
#   apps/mobile/scripts/android-store-shots.sh <apk> [output directory]
#
# STORE_DENSITY sets the screen's density, so that one emulator can stand in for a phone and for
# tablets. A screen that cannot be reached is named at the end and fails the run, after the others
# were still taken.
set -uo pipefail

apk=${1:?Usage: android-store-shots.sh <apk> [output directory]}
out=${2:-store-screenshots}
package=com.curolia.app
here=$(cd "$(dirname "$0")" && pwd)
map="native:South Island"
missed=""

mkdir -p "$out"

# The helpers below are those of android-smoke.sh.
read_screen() {
  adb shell rm -f /sdcard/screen.xml
  adb shell uiautomator dump /sdcard/screen.xml > /dev/null 2>&1 || return 1
  adb exec-out cat /sdcard/screen.xml > "$out/screen-now.xml" 2> /dev/null || return 1
  grep -q "</hierarchy>" "$out/screen-now.xml" || return 1
  mv "$out/screen-now.xml" "$out/screen.xml"
}

reread_screen() {
  for _ in 1 2 3 4 5; do
    if read_screen; then return 0; fi
    sleep 1
  done
  echo "The screen could not be read."
  return 1
}

wait_for() {
  for _ in $(seq 1 20); do
    sleep 3
    read_screen || continue
    if python3 "$here/android-screen.py" has "$out/screen.xml" "$1"; then return 0; fi
  done
  echo "\"$1\" did not appear on screen. On screen:"
  python3 "$here/android-screen.py" texts "$out/screen.xml" | sed 's/^/  /'
  return 1
}

tap() {
  local point
  point=$(python3 "$here/android-screen.py" point "$out/screen.xml" "$1") || {
    echo "Nothing to tap for \"$1\"."
    return 1
  }
  # shellcheck disable=SC2086
  adb shell input tap $point
}

drag() {
  local size width height
  size=$(adb shell wm size | tr -d '\r' | sed -n 's/.*: \([0-9]*\)x\([0-9]*\)$/\1 \2/p' | tail -1)
  width=${size% *}
  height=${size#* }
  adb shell input swipe $((width * ${3:-5} / 10)) $((height * $1 / 10)) $((width * ${4:-5} / 10)) $((height * $2 / 10)) 600
  sleep 2
}

scroll_to() {
  for _ in 1 2 3 4 5 6 7 8; do
    sleep 2
    if reread_screen; then
      if python3 "$here/android-screen.py" has "$out/screen.xml" "$1"; then return 0; fi
    fi
    drag "$2" "$3"
  done
  echo "\"$1\" was not found by scrolling."
  return 1
}

# Types into the field that has the focus, and again when a busy emulator lost some of the keys.
type_whole() {
  for _ in 1 2 3; do
    adb shell input text "$1" || return 1
    for _ in 1 2 3 4 5; do
      sleep 2
      reread_screen || return 1
      if python3 "$here/android-screen.py" has "$out/screen.xml" "$1"; then return 0; fi
    done
    adb shell input keyevent KEYCODE_MOVE_END
    # shellcheck disable=SC2046
    adb shell input keyevent $(printf 'KEYCODE_DEL %.0s' $(seq 60))
  done
  echo "\"$1\" could not be typed."
  return 1
}

# Saves the screen as it is, after a moment for photos and map tiles to arrive.
shot() {
  sleep "${2:-8}"
  adb exec-out screencap -p > "$out/$1.png"
  echo "Picture: $1"
}

# A clock at 9:41, a full battery and no notification icons in the status bar.
tidy_status_bar() {
  adb shell settings put global sysui_demo_allowed 1
  adb shell am broadcast -a com.android.systemui.demo -e command enter > /dev/null
  adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 0941 > /dev/null
  adb shell am broadcast -a com.android.systemui.demo -e command battery -e level 100 -e plugged false > /dev/null
  adb shell am broadcast -a com.android.systemui.demo -e command network -e wifi show -e level 4 -e mobile hide > /dev/null
  adb shell am broadcast -a com.android.systemui.demo -e command notifications -e visible false > /dev/null
}

# Back on the map, whatever the step before left open.
to_map() {
  adb shell am force-stop "$package"
  adb shell am start -W -n "$package/.MainActivity" > /dev/null
  wait_for "$map" && wait_for "native:Tag filters"
}

# Runs one screen's steps. When they fail the screen is noted and the app starts again on the map,
# so the screens after it are still taken.
screen() {
  echo "::group::$1"
  if ! "$1"; then
    missed="$missed $1"
    adb exec-out screencap -p > "$out/failed-$1.png"
    to_map || true
  fi
  echo "::endgroup::"
}

sign_in() {
  local email password
  # Short, because the picture of the sharing settings shows it.
  email="noor$(date +%s | tail -c 7)$((RANDOM % 90 + 10))@example.com"
  password="Store-$RANDOM-$RANDOM-$RANDOM"
  STORE_EMAIL=$email STORE_PASSWORD=$password python3 "$here/android-store-seed.py" "$here/../store/photos" || return 1
  wait_for "native:Log in" && tap "native:Log in" && wait_for "native:Forgot password?" || return 1
  tap "native:field:1" && sleep 1 && type_whole "$email" || return 1
  # The keyboard covers the password field, so it is reached with Tab instead of a tap.
  adb shell input keyevent TAB && sleep 1 && adb shell input text "$password" || return 1
  adb shell input keyevent ENTER
  wait_for "$map" || return 1
  # Every pin has a photo, which its marker shows once it is loaded.
  for _ in $(seq 1 12); do
    [ "$(adb logcat -d -s CuroliaMap | grep -c "Photo marker drawn")" -ge 6 ] && break
    sleep 5
  done
  # Starts again, because Android may still offer to save the password over the map.
  to_map
}

# Not the first screen: after typing with keys, Android draws the map darker, as the view that has
# the focus, until something is tapped.
the_map() {
  to_map || return 1
  wait_for "native:Tag filters" && shot map 20
}

# The search leads to a pin without knowing where its marker is on this screen.
open_pin() {
  wait_for "native:Search" && tap "native:Search" && wait_for "native:Close search" || return 1
  adb shell input text "Hokit"
  wait_for "native:Pins" && tap "native:Hokitika Gorge" && wait_for "native:Open pin"
}

pin() {
  open_pin && shot "pin-sheet${1:-}" 12 || return 1
  tap "native:Open pin" && wait_for "native:Back" && wait_for "native:Trip timeline" || return 1
  shot "pin-page${1:-}" 10
  drag 7 3 && shot "pin-page-photos${1:-}" 6
  adb shell input keyevent BACK
  wait_for "native:Open pin" || return 1
  adb shell input keyevent BACK
  wait_for "native:Tag filters"
}

timeline() {
  wait_for "native:Timeline" && tap "native:Timeline" && wait_for "native:November 2025" || return 1
  shot timeline 10
  tap "native:Timeline" && sleep 3
}

maps() {
  wait_for "$map" && tap "$map" && wait_for "native:Maps" || return 1
  shot maps 4
  adb shell input keyevent BACK
  wait_for "native:Tag filters" && tap "native:Tag filters" && wait_for "native:Filter by tag" || return 1
  shot tags 4
  adb shell input keyevent BACK
  wait_for "native:Tag filters"
}

gallery() {
  wait_for "native:Gallery" && tap "native:Gallery" && wait_for "native:oldest first" || return 1
  shot gallery 15
  drag 7 4 && shot gallery-scrolled 8
  drag 4 9 && drag 4 9
}

blog() {
  wait_for "native:Blog" && tap "native:Blog" && wait_for "native:Pin details" || return 1
  shot blog 15
  drag 7 3 && shot blog-scrolled 8
  drag 7 3 && shot blog-further 8
  drag 3 9 && drag 3 9 && drag 3 9
  wait_for "native:Map" && tap "native:Map" && wait_for "native:Tag filters"
}

sharing() {
  wait_for "native:Map settings" && tap "native:Map settings" && wait_for "native:Manage your map settings." || return 1
  shot map-settings 4
  scroll_to "native:Send invite" 7 4 && shot sharing-invite 3 || return 1
  # The three choices whole, with the chosen one, Private, last.
  scroll_to "native:Unlisted" 7 5 && drag 7 5 && shot sharing 3 || return 1
  adb shell input keyevent BACK
  wait_for "native:Tag filters"
}

plugins() {
  wait_for "native:Account" && tap "native:Account" && wait_for "native:Plugins" || return 1
  shot account-menu 3
  tap "native:Plugins" && wait_for "native:Enable *" || return 1
  shot plugins 4
  drag 7 3 && shot plugins-scrolled 3
  adb shell input keyevent BACK
  wait_for "native:Tag filters"
}

dark() {
  adb shell cmd uimode night yes
  to_map || return 1
  shot map-dark 20
  pin -dark || return 1
  wait_for "native:Gallery" && tap "native:Gallery" && wait_for "native:oldest first" || return 1
  shot gallery-dark 15
}

adb install -r "$apk" > /dev/null || exit 1
if [ -n "${STORE_DENSITY:-}" ]; then adb shell wm density "$STORE_DENSITY"; fi
echo "Screen: $(adb shell wm size | tr '\n' ' ') $(adb shell wm density | tr '\n' ' ')"
# For the forms in Play Console, which ask about some of these.
echo "Permissions the app asks for:"
adb shell dumpsys package "$package" | tr -d '\r' | sed -n '/requested permissions:/,/install permissions:/p' | grep permission | sort -u
tidy_status_bar
adb logcat -c
adb shell am start -W -n "$package/.MainActivity" > /dev/null

echo "::group::sign_in"
if ! sign_in; then
  adb exec-out screencap -p > "$out/failed-sign_in.png"
  echo "::endgroup::"
  echo "Could not sign in, so no pictures were taken."
  exit 1
fi
echo "::endgroup::"

for name in pin timeline maps the_map gallery blog sharing plugins dark; do
  screen "$name"
done

adb logcat -d > "$out/logcat.txt" 2> /dev/null || true
rm -f "$out/screen.xml" "$out/screen-now.xml"
if [ -n "$missed" ]; then
  echo "These screens could not be reached:$missed"
  exit 1
fi
echo "Took every picture."
