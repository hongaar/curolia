#!/usr/bin/env bash
# Starts the app on the connected emulator or phone and checks that it gets to its first screen.
# Prints what is on screen and any crash, and saves a screenshot, the screen's text and the device
# log, so the result can be read without seeing the device.
#
#   apps/mobile/scripts/android-smoke.sh <apk> [output directory]
set -euo pipefail

apk=${1:?Usage: android-smoke.sh <apk> [output directory]}
out=${2:-android-smoke}
package=com.curolia.app
# The app opens on the welcome page, which offers to log in.
expected="Log in"

mkdir -p "$out"
adb wait-for-device
adb install -r "$apk"
adb logcat -c
adb shell am start -W -n "$package/.MainActivity"

# The web view needs a moment to load the app; look at the screen until the text is there.
found=false
for _ in $(seq 1 30); do
  sleep 4
  adb shell uiautomator dump /sdcard/screen.xml > /dev/null 2>&1 || continue
  adb exec-out cat /sdcard/screen.xml > "$out/screen.xml"
  if grep -q "text=\"$expected\"" "$out/screen.xml"; then
    found=true
    break
  fi
done

adb exec-out screencap -p > "$out/screen.png"
adb logcat -d > "$out/logcat.txt"

echo "Text on screen:"
grep -o 'text="[^"]\+"' "$out/screen.xml" | sort -u | sed 's/^/  /' || echo "  (none)"

status=0
if grep -q "FATAL EXCEPTION" "$out/logcat.txt"; then
  echo "The app crashed:"
  grep -A 25 "FATAL EXCEPTION" "$out/logcat.txt" | head -60
  status=1
fi
if ! adb shell pidof "$package" > /dev/null; then
  echo "The app is not running any more."
  status=1
fi
if [ "$found" != "true" ]; then
  echo "\"$expected\" did not appear on screen. Messages from the web view:"
  grep "Capacitor/Console" "$out/logcat.txt" | tail -40 || true
  status=1
fi
[ "$status" -eq 0 ] && echo "The app started and shows its first screen."
exit "$status"
