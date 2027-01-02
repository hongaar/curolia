#!/usr/bin/env bash
# Starts the app on the connected emulator or phone and checks that it gets to its first screen.
# Prints what is on screen and any crash, and saves a screenshot, the screen's text and the device
# log, so the result can be read without seeing the device.
#
#   apps/mobile/scripts/android-smoke.sh <apk> [output directory]
#
# With ANDROID_SMOKE_SIGN_UP=1 it also creates an account, checks that the session is kept in
# native storage, opens a native screen with it, and checks that the app is still signed in after
# a restart. Only for builds that use the
# staging database: every run leaves an account behind.
set -euo pipefail

apk=${1:?Usage: android-smoke.sh <apk> [output directory]}
out=${2:-android-smoke}
package=com.curolia.app
here=$(cd "$(dirname "$0")" && pwd)
status=0

mkdir -p "$out"

# Saves what is on screen now. uiautomator reports success when it could not read a busy screen and
# leaves its last file in place, so that file goes first: an old screen must not pass for this one.
read_screen() {
  adb shell rm -f /sdcard/screen.xml
  adb shell uiautomator dump /sdcard/screen.xml > /dev/null 2>&1 || return 1
  adb exec-out cat /sdcard/screen.xml > "$out/screen-now.xml" 2> /dev/null || return 1
  grep -q "</hierarchy>" "$out/screen-now.xml" || return 1
  mv "$out/screen-now.xml" "$out/screen.xml"
}

# The same, for a step that needs the screen as it is after the one before it.
reread_screen() {
  for _ in 1 2 3 4 5; do
    if read_screen; then return 0; fi
    sleep 1
  done
  echo "The screen could not be read."
  return 1
}

# Looks at the screen until one of its texts matches, for at most two minutes.
wait_for() {
  for _ in $(seq 1 30); do
    sleep 4
    read_screen || continue
    if python3 "$here/android-screen.py" has "$out/screen.xml" "$1"; then return 0; fi
  done
  echo "\"$1\" did not appear on screen."
  unread_screen
  return 1
}

# Says why the screen's text could not be read, when it could not: what the reader answered, which
# window has the focus, and what the app was busy with.
unread_screen() {
  read_screen && return 0
  echo "The screen's text could not be read:"
  adb shell uiautomator dump /sdcard/screen.xml 2>&1 | tail -3 | sed 's/^/  /'
  adb shell dumpsys window | grep -E "mCurrentFocus|mFocusedApp" | sed 's/^ */  /'
  adb shell top -H -b -n 1 -m 5 -p "$(adb shell pidof "$package" | tr -d '\r')" 2>&1 | tail -6 | sed 's/^/  /'
  adb logcat -d -t 40 -s CuroliaNav:* Choreographer:* AndroidRuntime:* UiAutomation:* | sed 's/^/  /'
}

# Taps the middle of the first thing on screen with this text, or the nth text field ("field:1").
tap() {
  local point
  point=$(python3 "$here/android-screen.py" point "$out/screen.xml" "$1") || {
    echo "Nothing to tap for \"$1\"."
    return 1
  }
  # shellcheck disable=SC2086
  adb shell input tap $point
}

# Saves a screenshot under a name. The check prints small copies of them in a step of their own
# (android-print-pictures.sh), so that this log stays readable.
report() {
  adb exec-out screencap -p > "$out/$1.png"
  echo "Screenshot: $1"
  echo "Text on screen ($1):"
  # Never an API key, which the screen shows once when it is made.
  python3 "$here/android-screen.py" texts "$out/screen.xml" | sed -e 's/cur_live_[0-9a-f]*/cur_live_…/g' -e 's/^/  /'
}

# Types into the field that has the focus, and again when the text did not arrive whole: a busy
# emulator loses some of the keys. It can also be slow to show them, so the text gets some time
# before it counts as lost.
type_whole() {
  for _ in 1 2 3; do
    adb shell input text "$1" || return 1
    for _ in 1 2 3 4 5; do
      sleep 2
      reread_screen || return 1
      if python3 "$here/android-screen.py" has "$out/screen.xml" "$1"; then return 0; fi
    done
    echo "Only a part of \"$1\" arrived; typing it again."
    adb shell input keyevent KEYCODE_MOVE_END
    # shellcheck disable=SC2046
    adb shell input keyevent $(printf 'KEYCODE_DEL %.0s' $(seq 60))
  done
  echo "\"$1\" could not be typed."
  return 1
}

# The new account's password, which the settings ask for when it is changed.
password="Check-$RANDOM-$RANDOM"

# Signs up on the screen Android draws itself. Signing in first, to an account that does not
# exist yet, shows that the web app's answer reaches the screen.
native_sign_up() {
  wait_for "native:Log in" && report welcome || return 1
  tap "native:Sign up" && wait_for "native:Create account" || return 1
  tap "native:Sign in" && wait_for "native:Forgot password?" || return 1
  # Android's back button leads from "forgot password" back to sign in.
  tap "native:Forgot password?" && wait_for "native:Send reset link" || return 1
  adb shell input keyevent BACK
  # The screen is drawn anew from the address, which still says "sign up".
  wait_for "native:Create account" || return 1
  tap "native:Sign in" && wait_for "native:Use a passkey" || return 1
  tap "native:field:1" && sleep 1 && type_whole "$1" || return 1
  # The keyboard covers the password field, so it is reached with Tab instead of a tap.
  adb shell input keyevent TAB && sleep 1 || return 1
  adb shell input text "$password" || return 1
  adb shell input keyevent ENTER
  wait_for "native:Invalid login credentials" || return 1
  report sign-in
  wait_for "native:Sign up" && tap "native:Sign up" && wait_for "native:Create account" || return 1
  # Without agreeing to the terms the button does nothing, so the sign up screen stays.
  tap "native:Create account" && sleep 4 && reread_screen || return 1
  python3 "$here/android-screen.py" has "$out/screen.xml" "native:Agree to the terms" || {
    echo "An account was made without agreeing to the terms."
    return 1
  }
  tap "native:Agree to the terms" && sleep 2 && reread_screen || return 1
  report sign-up
  tap "native:Create account" || return 1
  echo "Was refused on the native sign in screen with the web app's message, then agreed to the terms and signed up there."
}

# A new account gets the welcome tour over its map: five steps, the second of which names the map.
tour() {
  wait_for "native:Take the tour" && report tour || return 1
  tap "native:Take the tour" && wait_for "native:Everything lives on a map" || return 1
  tap "native:Next" && wait_for "native:Drop your first pin" || return 1
  tap "native:Next" && wait_for "native:Make it your own" || return 1
  tap "native:Next" && wait_for "native:Explore plugins" || return 1
  report tour-end
  tap "native:Finish" || return 1
  # Someone who typed a password is then asked to add a passkey. None can be made here, so: not now.
  wait_for "native:Sign in faster next time" && report passkey-offer || return 1
  tap "native:Not now" && wait_for "native:Search" || return 1
  if python3 "$here/android-screen.py" has "$out/screen.xml" "native:Skip"; then
    echo "The welcome tour is still up after \"Finish\"."
    return 1
  fi
  echo "Walked through the welcome tour."
}

sign_up() {
  # The name of the map a new account opens on.
  local signed_in="native:My map"
  local email="android-check-$(date +%s)-$RANDOM@example.com"
  native_sign_up "$email" || return 1
  # The tour lies over the map in a window of its own, so the map's name is read after it.
  tour || return 1
  wait_for "$signed_in" || return 1
  report signed-in

  if ! adb shell run-as "$package" cat shared_prefs/session.xml | grep -q refresh_token; then
    echo "The session is not in native storage."
    return 1
  fi

  adb shell run-as "$package" cat shared_prefs/session.xml | python3 "$here/android-seed-pins.py" || return 1

  if [ "${ANDROID_SMOKE_ONLY:-}" = "location" ]; then
    map_location
    return
  fi

  native_screen || return 1

  adb shell am force-stop "$package"
  adb shell am start -W -n "$package/.MainActivity" > /dev/null
  wait_for "$signed_in" || return 1
  # The tour is for the first time only.
  sleep 8 && reread_screen || return 1
  if python3 "$here/android-screen.py" has "$out/screen.xml" "native:Take the tour"; then
    echo "The welcome tour came back after a restart."
    return 1
  fi
  local opened="Opened with the native screen map" launches
  # One line for each start: the last one is this restart's.
  launches=$(adb logcat -d -s CuroliaLaunch | grep "Opened with" || true)
  echo "$launches"
  if [ "$(echo "$launches" | wc -l)" -lt 2 ] || ! echo "$launches" | tail -1 | grep -q "$opened"; then
    echo "The opening screen with the logo did not make place for the first screen."
    return 1
  fi
  # Time for the map's tiles and pins, so the last picture shows them.
  sleep 15
  # The app hears at once about new notifications while it is on screen.
  if ! adb logcat -d -s CuroliaLive | grep -q "Listening for notifications"; then
    echo "The app is not listening for new notifications."
    adb logcat -d -s CuroliaLive | tail -5
    return 1
  fi
  echo "Signed up, and still signed in after a restart."
  map_controls || return 1
}

# Opens the native map's list of maps, then keeps only the pins with the seeded tag.
map_controls() {
  # Lisbon has a photo, which its marker shows once it is loaded.
  for _ in 1 2 3 4 5 6; do
    adb logcat -d -s CuroliaMap | grep -q "Photo marker drawn" && break
    sleep 5
  done
  if ! adb logcat -d -s CuroliaMap | grep -q "Photo marker drawn"; then
    echo "The pin's photo did not appear on its marker."
    return 1
  fi
  report photo-marker
  tap "native:My map" && wait_for "native:Maps" || return 1
  report map-picker
  adb shell input keyevent BACK
  wait_for "native:Tag filters" && tap "native:Tag filters" && wait_for "native:Filter by tag" || return 1
  tap "native:Food" && wait_for "native:Show all pins" || return 1
  report tag-filter
  adb shell input keyevent BACK
  wait_for "native:Map credits" && tap "native:Map credits" && wait_for "native:OpenStreetMap" || return 1
  report map-credits
  adb shell input keyevent BACK
  echo "Opened the list of maps and credits, and filtered the map by a tag."
  map_search || return 1
  map_location || return 1
  map_speed || return 1
  pin_page || return 1
  close_sheet || return 1
  sleep 3
  marker_menu || return 1
  map_lists || return 1
  pin_delete || return 1
  pin_add || return 1
  map_timeline || return 1
  settings || return 1
  push_tap || return 1
  profile || return 1
  map_settings || return 1
  whats_new || return 1
  plugins || return 1
  map_explore || return 1
  pin_reaction || return 1
  blog_summary || return 1
  map_plugins || return 1
  public_profile || return 1
  small_pages || return 1
  site_links || return 1
  tags || return 1
  new_map || return 1
  sign_out || return 1
}

# Taps the button that sends a form in a sheet. The keyboard may cover it, and the back button
# then takes the keyboard away first.
send_form() {
  sleep 1
  reread_screen || return 1
  if ! python3 "$here/android-screen.py" has "$out/screen.xml" "native:$1"; then
    adb shell input keyevent BACK
  fi
  wait_for "native:$1" && tap "native:$1"
}

# Waits, for at most 20 seconds, until the tag forms say this in the device's log.
tags_did() {
  for _ in $(seq 1 10); do
    adb logcat -d -s CuroliaTags | grep -q "$1" && return 0
    sleep 2
  done
  echo "The tag form did not get to \"$1\"."
  return 1
}

# Makes a tag from the native map's list of tags and gives it another color.
tags() {
  wait_for "native:Tag filters" && tap "native:Tag filters" && wait_for "native:New tag…" || return 1
  tap "native:New tag…" && wait_for "native:Create tag" || return 1
  tap "native:field:2" && sleep 1 && type_whole "Hikes" || return 1
  report tag-new
  send_form "Create tag" && tags_did "Tag added" || return 1
  wait_for "native:Tag filters" && tap "native:Tag filters" && wait_for "native:Edit tag Hikes" || return 1
  tap "native:Edit tag Hikes" && wait_for "native:Save tag" || return 1
  tap "native:Color 20" && sleep 1 && send_form "Save tag" && tags_did "Tag changed" || return 1
  wait_for "native:Tag filters" && tap "native:Tag filters" && wait_for "native:Hikes" || return 1
  report tag-changed
  adb shell input keyevent BACK
  wait_for "native:Fit pins" || return 1
  echo "Made a tag on the native map and gave it another color."
}

# Makes a second map from the list of maps; the app then opens it, and the list has both.
new_map() {
  wait_for "native:My map" && tap "native:My map" && wait_for "native:New map…" || return 1
  tap "native:New map…" && wait_for "native:Create" || return 1
  tap "native:field:2" && sleep 1 && type_whole "Second" || return 1
  report map-new
  send_form "Create" || return 1
  # The form closes once the map is made; until then its field also says "Second".
  for _ in $(seq 1 15); do
    sleep 2
    reread_screen || continue
    python3 "$here/android-screen.py" has "$out/screen.xml" "native:Create" || break
  done
  wait_for "native:Second" && tap "native:Second" && wait_for "native:New map…" && wait_for "native:My map" || return 1
  report map-made
  adb shell input keyevent BACK
  wait_for "native:Account" || return 1
  echo "Made a second map, which opened, and found both in the list of maps."
}

# Waits until an app other than ours is in front, which for a web page is the browser.
wait_for_browser() {
  for _ in $(seq 1 15); do
    sleep 2
    if adb shell dumpsys activity activities | grep -m 1 "ResumedActivity" | grep -v "$package" | grep -qi "chrome\|browser"; then return 0; fi
  done
  echo "$1 did not open in the browser. In front is:"
  adb shell dumpsys activity activities | grep "ResumedActivity" || true
  return 1
}

# Opens links to the site as another app would. This build is not signed with the key the site
# names, so the script allows the links by hand, as a person can in Android's settings.
site_links() {
  local view="am start -a android.intent.action.VIEW -c android.intent.category.BROWSABLE"
  adb shell pm set-app-links-user-selection --user 0 --package "$package" true curolia.com || return 1
  adb shell "$view -d https://curolia.com/privacy" > /dev/null
  wait_for "native:Privacy Policy" || return 1
  report site-link
  # A page for the browser: Android itself leaves it there.
  adb shell "$view -d 'https://curolia.com/reset-password#token=check'" > /dev/null
  wait_for_browser "The link in an email" || return 1
  # Android before 15 sends such a page to the app, which hands it to the browser.
  adb shell "$view -d https://curolia.com/for/travel -n $package/.MainActivity" > /dev/null
  wait_for_browser "A page without a screen in the app" || return 1
  adb shell "$view -d https://curolia.com/" > /dev/null
  wait_for "native:Account" || return 1
  echo "Links to the site opened the app, and the site's other pages the browser."
}

# Signs out from the account menu, which ends on the native welcome. Android's back button
# then leaves the app instead of going back into the pages of the account.
sign_out() {
  wait_for "native:Account" && tap "native:Account" && wait_for "native:Sign out" || return 1
  tap "native:Sign out" && wait_for "native:Log in" || return 1
  report signed-out
  adb shell input keyevent BACK
  sleep 5
  reread_screen || return 1
  if python3 "$here/android-screen.py" has "$out/screen.xml" "Log in"; then
    echo "The app is still open after the back button on the welcome."
    return 1
  fi
  echo "Signed out to the native welcome, and the back button left the app."
}

# Opens "About" from the account menu and from there a text, the licenses, the API docs with one
# endpoint, and the API keys, where it makes a key and revokes it. All are drawn by Android itself.
small_pages() {
  wait_for "native:Account" && tap "native:Account" && wait_for "native:About" || return 1
  tap "native:About" && wait_for "native:Privacy Policy" || return 1
  report about
  tap "native:Privacy Policy" && wait_for "native:Back" && wait_for "native:Privacy Policy" || return 1
  report privacy
  adb shell input keyevent BACK
  wait_for "native:Open source licenses" && tap "native:Open source licenses" && wait_for "native:Map tiles and data" || return 1
  # The lists of the app's own libraries and of the web app's packages, closed.
  scroll_to "native:View all*" 7 4 && report licenses || return 1
  adb shell input keyevent BACK
  wait_for "native:Developers & API" && tap "native:Developers & API" && wait_for "native:Getting started" || return 1
  report developers
  scroll_to "native:GET" 7 3 && tap "native:GET" && wait_for "native:Example request" || return 1
  report api-endpoint
  # Closes the endpoint and leads back to the docs, not to the map.
  adb shell input keyevent BACK
  wait_for "native:GET" && scroll_to "native:Manage API keys" 3 7 || return 1
  tap "native:Manage API keys" && wait_for "native:Create a key" || return 1
  # The list of keys is below the form, past the edge of a small screen.
  scroll_to "native:No API keys yet." 7 4 && scroll_to "native:Create a key" 3 7 || return 1
  tap "native:field:1" && sleep 1 && adb shell input text "Check" || return 1
  adb shell input keyevent BACK
  scroll_to "native:Create API key" 7 4 && tap "native:Create API key" || return 1
  wait_for "native:New API key" && wait_for "native:Done" && tap "native:Done" || return 1
  scroll_to "native:Revoke*" 7 4 || return 1
  report api-keys
  tap "native:Revoke*" && wait_for "native:Revoke key" && tap "native:Revoke key" || return 1
  scroll_to "native:No API keys yet." 7 4 || return 1
  adb shell input keyevent BACK
  wait_for "native:Curolia API" || return 1
  adb shell input keyevent BACK
  wait_for "native:About Curolia" || return 1
  adb shell input keyevent BACK
  wait_for "native:Account" || return 1
  echo "Opened About, a text, the licenses, the API docs and the API keys, and made and revoked a key."
}

# Opens the person's own public profile, which Android draws itself, from What's new, and its list of followers.
public_profile() {
  wait_for "native:Account" && tap "native:Account" && wait_for "native:What's new" || return 1
  tap "native:What's new" && wait_for "native:View my profile" || return 1
  tap "native:View my profile" && wait_for "native:Edit profile" || return 1
  report public-profile
  # The number opens the list of followers, which a new account has none of.
  wait_for "native:Followers:*" && tap "native:Followers:*" || return 1
  wait_for "native:No followers yet." || return 1
  report followers
  # Android's back button closes the list first, then leaves the page.
  adb shell input keyevent BACK
  sleep 2
  adb shell input keyevent BACK
  wait_for "native:View my profile" || return 1
  adb shell input keyevent BACK
  wait_for "native:Account" || return 1
  echo "Opened the native public profile from What's new, and its empty list of followers."
}

# Opens the list of plugins Android draws itself from the account menu and turns one on, which
# the web app does.
plugins() {
  wait_for "native:Account" && tap "native:Account" && wait_for "native:Plugins" || return 1
  tap "native:Plugins" && wait_for "native:Enable *" || return 1
  report plugins
  # Comments and reactions, so that the pin's page has something of a plugin to show afterwards.
  scroll_to "native:Enable Comments" 7 4 && tap "native:Enable Comments" || return 1
  sleep 3
  # A plugin with a choice of its own, which opens inside its card and is saved at once.
  scroll_to "native:Enable Directions" 7 4 && tap "native:Enable Directions" || return 1
  scroll_to "native:Set up Directions" 7 5 && tap "native:Set up Directions" || return 1
  scroll_to "native:Navigation app: Google Maps" 7 5 && tap "native:Navigation app: Google Maps" || return 1
  wait_for "native:Waze" && tap "native:Waze" && wait_for "native:Navigation app: Waze" || return 1
  sleep 3
  # Its row may be only half above the screen's edge, where a tap misses the switch.
  scroll_to "native:Enable Reactions" 7 4 && drag 7 5 && wait_for "native:Enable Reactions" || return 1
  tap "native:Enable Reactions" || return 1
  for _ in 1 2 3 4 5; do
    sleep 2
    adb logcat -d -s CuroliaPlugins | grep -q "is now on" && break
  done
  if ! adb logcat -d -s CuroliaPlugins | grep -q "is now on"; then
    echo "The plugin was not turned on."
    return 1
  fi
  report plugins-on
  adb shell input keyevent BACK
  wait_for "native:Account" || return 1
  echo "Opened the native plugins list from the account menu and turned a plugin on."
}

# Turns on the plugin with the Explore chips for places, taps one on the map and waits for what
# the `places` function answers. Whatever it finds, the map must say that it drew the answer.
map_explore() {
  wait_for "native:Account" && tap "native:Account" && wait_for "native:Plugins" || return 1
  tap "native:Plugins" && wait_for "native:Enable *" || return 1
  # The plugin is experimental, and those show only after their switch at the end of the list.
  scroll_to "native:Show experimental plugins" 7 4 && drag 7 5 && wait_for "native:Show experimental plugins" || return 1
  tap "native:Show experimental plugins" || return 1
  # Its row may be only half above the screen's edge, where a tap misses the switch.
  scroll_to "native:Enable Points of interest" 7 4 && drag 7 5 && wait_for "native:Enable Points of interest" || return 1
  tap "native:Enable Points of interest" || return 1
  sleep 4
  adb shell input keyevent BACK
  wait_for "native:Coffee" || return 1
  report map-explore-chips
  tap "native:Coffee" && wait_for "native:Close Coffee" || return 1
  for _ in 1 2 3 4 5 6 7 8 9 10 11 12 13 14 15 16 17 18 19 20; do
    adb logcat -d -s CuroliaMap | grep -q "Explore shows" && break
    sleep 2
  done
  if ! adb logcat -d -s CuroliaMap | grep -q "Explore shows"; then
    echo "The map did not show what Explore found:"
    adb logcat -d -s CuroliaMap | tail -5 | sed 's/^/  /'
    return 1
  fi
  adb logcat -d -s CuroliaMap | grep "Explore shows" | tail -1 | sed 's/^/  /'
  report map-explore
  tap "native:Close Coffee" && wait_for "native:Search" || return 1
  echo "Turned on the places plugin and explored coffee places on the native map."
}

# Reacts to a pin on its native page, now that the Reactions plugin is on.
pin_reaction() {
  wait_for "native:Search" && tap "native:Search" && wait_for "native:Close search" || return 1
  # Not the whole name: the tap below must find the pin in the results, not the typed text.
  adb shell input text "Rom"
  wait_for "native:Pins" || return 1
  tap "native:Rome" && wait_for "native:Open pin" || return 1
  tap "native:Open pin" && wait_for "native:Back" || return 1
  # The first of the offered reactions.
  scroll_to "native:React *" 7 4 && tap "native:React *" || return 1
  for _ in 1 2 3 4 5; do
    sleep 2
    adb logcat -d -s CuroliaPin | grep -q "Reaction stored" && break
  done
  if ! adb logcat -d -s CuroliaPin | grep -q "Reaction stored"; then
    echo "The reaction was not stored."
    return 1
  fi
  report pin-reaction
  # A comment: the field is below the reactions, and the keyboard is put away before posting.
  scroll_to "native:Post comment" 7 4 && tap "native:field:1" && sleep 1 || return 1
  adb shell input text "Lovely"
  sleep 1
  adb shell input keyevent BACK
  wait_for "native:Post comment" && tap "native:Post comment" || return 1
  for _ in 1 2 3 4 5; do
    sleep 2
    adb logcat -d -s CuroliaPin | grep -q "Comment stored" && break
  done
  if ! adb logcat -d -s CuroliaPin | grep -q "Comment stored"; then
    echo "The comment was not stored."
    return 1
  fi
  wait_for "native:Delete your comment" || return 1
  report pin-comment
  adb shell input keyevent BACK
  wait_for "native:Open pin" || return 1
  adb shell input keyevent BACK
  wait_for "native:Account" || return 1
  echo "Reacted to a pin and wrote a comment on its native page."
}

# Sees in the blog what the plugins count for the pin that was just reacted to. The blog was open
# before that, so it must have asked again.
blog_summary() {
  wait_for "native:Blog" && tap "native:Blog" && wait_for "native:Filter by tag" || return 1
  scroll_to "native:1 comment" 7 4 || scroll_to "native:1 comment" 4 7 || return 1
  report blog-summary
  tap "native:Map" && wait_for "native:Tag filters" || return 1
  echo "Saw the reaction and the comment in the blog."
}

# What a plugin does on the map, at the end of the native map settings: lets visitors who are not
# signed in react to pins.
map_plugins() {
  wait_for "native:Map settings" && tap "native:Map settings" && wait_for "native:Manage your map settings." || return 1
  # In steps, because one scroll_to gives up before it reaches the end of this long form.
  scroll_to "native:Save" 8 3 && scroll_to "native:Delete map*" 8 3 || return 1
  scroll_to "native:Allow signed-out visitors to react*" 8 3 && tap "native:Allow signed-out visitors to react*" || return 1
  map_settings_did "Plugin reactions: Anonymous is now on" || return 1
  report map-plugins
  adb shell input keyevent BACK
  wait_for "native:Account" || return 1
  echo "Let visitors react to pins, in the native map settings."
}

# Opens What's new, which Android draws itself, from the account menu.
whats_new() {
  wait_for "native:Account" && tap "native:Account" && wait_for "native:What's new" || return 1
  tap "native:What's new" && wait_for "native:Recently updated maps" || return 1
  report whats-new
  wait_for "native:View my profile" || return 1
  adb shell input keyevent BACK
  wait_for "native:Account" || return 1
  echo "Opened the native What's new from the account menu."
}

# Opens the map's settings Android draws itself from the map, turns on the terrain and the
# route lines and saves.
map_settings() {
  wait_for "native:Map settings" && tap "native:Map settings" && wait_for "native:Manage your map settings." || return 1
  report map-settings
  # A new map is a street map, which is the one that can show terrain.
  scroll_to "native:Terrain" 8 4 && tap "native:Terrain" || return 1
  scroll_to "native:Connect dated pins*" 8 4 && tap "native:Connect dated pins*" || return 1
  scroll_to "native:Save" 7 4 && tap "native:Save" || return 1
  for _ in 1 2 3 4 5; do
    sleep 2
    adb logcat -d -s CuroliaMapSettings | grep -q "Map settings saved" && break
  done
  if ! adb logcat -d -s CuroliaMapSettings | grep -q "Map settings saved"; then
    echo "The map's settings were not saved."
    return 1
  fi
  scroll_to "native:Map settings saved" 7 5 || return 1
  report map-settings-saved
  map_sharing || return 1
  map_cover || return 1
  adb shell input keyevent BACK
  wait_for "native:Account" || return 1
  echo "Opened the native map settings from the list of maps, turned on the terrain and the route lines and saved."
  map_overlays || return 1
}

# Back on the map, which now draws what the settings turned on: the line between the dated pins
# and the hills. The picture shows them; the log says that the map was handed them.
map_overlays() {
  for said in "Route drawn through" "Terrain drawn"; do
    for _ in 1 2 3 4 5; do
      adb logcat -d -s CuroliaMap | grep -q "$said" && break
      sleep 2
    done
    if ! adb logcat -d -s CuroliaMap | grep -q "$said"; then
      echo "The map did not say \"$said\" after its settings turned that on:"
      adb logcat -d -s CuroliaMap | tail -5 | sed 's/^/  /'
      return 1
    fi
  done
  # The hills' tiles take a moment to arrive.
  sleep 5
  report map-route
  echo "The map draws its route and terrain after the settings turned them on."
}

# Waits, for at most 20 seconds, until the native map settings say this in the device's log.
map_settings_did() {
  for _ in 1 2 3 4 5 6 7 8 9 10; do
    sleep 2
    adb logcat -d -s CuroliaMapSettings | grep -q "$1" && return 0
  done
  echo "The map settings did not say \"$1\":"
  adb logcat -d -s CuroliaMapSettings | tail -5 | sed 's/^/  /'
  return 1
}

# Further down the open map settings: invites someone, takes that back, makes the map unlisted,
# which shows its public link, and is refused to delete the only map.
map_sharing() {
  scroll_to "native:Send invite" 8 4 && tap "native:field:1" && sleep 1 || return 1
  adb shell input text "invited-$RANDOM@example.com"
  sleep 1
  adb shell input keyevent BACK
  scroll_to "native:Send invite" 7 5 && tap "native:Send invite" && map_settings_did "Invitation sent" || return 1
  scroll_to "native:Cancel the invitation of*" 5 6 || return 1
  report map-invited
  tap "native:Cancel the invitation of*" && map_settings_did "Invitation cancelled" || return 1
  scroll_to "native:Unlisted" 7 4 && tap "native:Unlisted" && map_settings_did "Map is now unlisted" || return 1
  scroll_to "native:Copy link" 7 4 || return 1
  report map-unlisted
  scroll_to "native:Delete map*" 7 4 && scroll_to "native:Delete map…" 7 5 && tap "native:Delete map…" || return 1
  wait_for "native:Delete map?" && tap "native:Delete map" || return 1
  wait_for "native:You cannot delete your only map" || return 1
  report map-delete-refused
  tap "native:Cancel" || return 1
  sleep 2
  echo "Invited someone to the map, took that back, made the map unlisted and was refused to delete the only map."
}

# Back up in the open map settings: makes a pin's photo the map's cover.
map_cover() {
  scroll_to "native:Choose from pin photos" 2 8 && tap "native:Choose from pin photos" || return 1
  wait_for "native:Pin photo 1" || return 1
  sleep 3
  report map-cover-photos
  tap "native:Pin photo 1" && map_settings_did "Cover photo updated" || return 1
  scroll_to "native:The map's cover photo" 4 6 || return 1
  sleep 4
  report map-cover
  echo "Made a pin's photo the map's cover."
}

# Opens the public profile from the account menu and from there the form, which Android draws
# itself, makes the profile unlisted and saves a name, which the web app does.
profile() {
  wait_for "native:Account" && tap "native:Account" && wait_for "native:Sign out" || return 1
  # The menu opens the public page, which leads to the form.
  tap "native:Profile" && wait_for "native:Edit profile" || return 1
  tap "native:Edit profile" && wait_for "native:Upload photo" || return 1
  report profile
  tap "native:field:1" && sleep 1 && adb shell input text "Anna" || return 1
  # Closes the keyboard, which covers the lower half of the form.
  adb shell input keyevent BACK
  # A new profile is public.
  scroll_to "native:Unlisted" 7 4 && tap "native:Unlisted" || return 1
  for _ in 1 2 3 4 5; do
    sleep 2
    adb logcat -d -s CuroliaProfile | grep -q "Profile is now unlisted" && break
  done
  if ! adb logcat -d -s CuroliaProfile | grep -q "Profile is now unlisted"; then
    echo "The profile was not made unlisted."
    return 1
  fi
  scroll_to "native:Save changes" 7 4 && tap "native:Save changes" || return 1
  scroll_to "native:Profile saved" 7 5 || return 1
  report profile-saved
  adb shell input keyevent BACK
  wait_for "native:Edit profile" || return 1
  adb shell input keyevent BACK
  wait_for "native:Account" || return 1
  echo "Opened the native public profile from the account menu and its form from there, made it unlisted and saved a name."
}

# Opens and fills in the password form at the end of the native settings; the web app changes the password.
change_password() {
  scroll_to "native:Change password" 7 3 && tap "native:Change password" || return 1
  scroll_to "native:Current password" 7 5 || return 1
  tap "native:Current password" && sleep 1 && adb shell input text "$password" || return 1
  # The keyboard covers the next fields, so they are reached with Tab instead of a tap.
  adb shell input keyevent TAB && sleep 1 && adb shell input text "New-$password" || return 1
  adb shell input keyevent TAB && sleep 1 && adb shell input text "New-$password" || return 1
  adb shell input keyevent ENTER
  for _ in 1 2 3 4 5; do
    sleep 2
    adb logcat -d -s CuroliaSettings | grep -q "Password changed" && break
  done
  if ! adb logcat -d -s CuroliaSettings | grep -q "Password changed"; then
    echo "The password was not changed."
    return 1
  fi
  scroll_to "native:Password changed*" 7 5 || return 1
  report settings-password
}

# A passkey cannot be made here: Android only allows that in the app as Google Play signs it.
passkeys() {
  scroll_to "native:No passkeys yet." 7 4 || return 1
  report settings-passkeys
}

# Opens the account menu on the native map and the settings Android draws itself, chooses the
# dark theme, which goes to the web app and comes back, saves a notification choice and changes
# the password.
settings() {
  wait_for "native:Account" && tap "native:Account" && wait_for "native:Sign out" || return 1
  report account-menu
  tap "native:Settings" && wait_for "native:Push notifications" || return 1
  tap "native:Dark" || return 1
  for _ in 1 2 3 4 5; do
    sleep 2
    adb logcat -d -s CuroliaSettings | grep -q "theme is dark" && break
  done
  if ! adb logcat -d -s CuroliaSettings | grep -q "theme is dark"; then
    echo "The app did not take the theme chosen on the settings screen."
    return 1
  fi
  # With push notifications on, the app asks Android's permission once the account changes, and that
  # question would cover the screen. This answers it beforehand, as "Don't allow" for good.
  adb shell pm set-permission-flags "$package" android.permission.POST_NOTIFICATIONS user-fixed || return 1
  # Reads the screen again before each tap: the line under the theme is gone, so the rest moved up.
  wait_for "native:Push notifications" && tap "native:Push notifications" || return 1
  # The button may be below the screen's edge, where the screen's text does not list it.
  scroll_to "native:Save notification preferences" 7 4 && tap "native:Save notification preferences" || return 1
  scroll_to "native:Notification preferences saved" 7 5 || return 1
  report settings
  change_password || return 1
  passkeys || return 1
  # Back to how it was, for whoever looks at later pictures.
  scroll_to "native:System" 3 8 && tap "native:System" && wait_for "native:Active appearance*" || return 1
  adb shell input keyevent BACK
  wait_for "native:Account" || return 1
  echo "Opened the native settings from the account menu, chose a theme, saved a notification choice and changed the password."
}

# Starts the app as Android does when a push notification is tapped: with the values of the message.
# The emulator's app has no Firebase, so no real message can arrive.
push_tap() {
  adb shell am start -n "$package/.MainActivity" --es action_path /plugins > /dev/null || return 1
  wait_for "native:Plugins" || return 1
  report push-tap
  adb shell input keyevent BACK
  wait_for "native:Account" || return 1
  echo "Opened the address of a tapped push notification, and went back to the map."
}

# Switches to the gallery and the blog, which Android draws itself, and back to the map.
map_lists() {
  wait_for "native:Gallery" && tap "native:Gallery" && wait_for "native:oldest first" || return 1
  wait_for "native:4 Mar 2026" && scroll_to "native:1 photo" 7 5 || return 1
  # The tag chosen on the map still filters here; its button shows how many are chosen.
  wait_for "native:1" && tap "native:Filter by tag" && wait_for "native:Show all pins" || return 1
  # The open sheet hides the list from the screen's text, so the pins are looked for once it is closed.
  tap "native:Show all pins" || return 1
  sleep 2
  adb shell input keyevent BACK
  # The end of a card may be below the screen's edge, under the header.
  scroll_to "native:2 Mar 2026" 7 5 || return 1
  sleep 5
  report gallery
  # A pin's page slides up over the gallery, and Android's back button slides it down again.
  tap "native:2 Mar 2026" && wait_for "native:Back" || return 1
  report gallery-pin
  # After a swipe to the next pin, back still leads to the gallery, and another pin opens from there.
  drag 5 5 8 2 && wait_for "native:The tram" || return 1
  adb shell input keyevent BACK
  wait_for "native:chronological" && wait_for "native:2 Mar 2026" || return 1
  tap "native:2 Mar 2026" && wait_for "native:Back" || return 1
  adb shell input keyevent BACK
  # Back at the top, where the header's sentence is.
  wait_for "native:Filter by tag" && scroll_to "native:chronological" 4 8 || return 1
  tap "native:chronological" && wait_for "native:Order" || return 1
  tap "native:Created" && wait_for "native:newest first" || return 1
  # The blog is a screen of its own, so it shows the order only if the phone kept it.
  tap "native:Blog" && wait_for "native:The tram" && wait_for "native:created" || return 1
  sleep 5
  report blog
  # A photo opens over the whole screen, and Android's back button leads back to the blog.
  scroll_to "native:Photo" 7 4 || return 1
  # Off the screen's end, where the switch between the views could take the tap.
  drag 6 4
  wait_for "native:Photo" && tap "native:Photo" && wait_for "native:Close photo" || return 1
  report blog-photo
  adb shell input keyevent BACK
  wait_for "native:Pin details" || return 1
  # Once scrolled only the logo is in view; a tap on it opens the bar with the account button.
  wait_for "native:Show toolbar" && tap "native:Show toolbar" && wait_for "native:Curolia" || return 1
  report blog-toolbar
  tap "native:Account" && wait_for "native:Sign out" || return 1
  report blog-account
  adb shell input keyevent BACK
  wait_for "native:Pin details" || return 1
  list_search || return 1
  echo "Looked at the gallery and the blog, changed their tags and order, and went back to the map."
}

# Searches from the blog: a pin opens on its page, and a place on the map, which ends up in front.
list_search() {
  tap "native:Search" && wait_for "native:Actions" || return 1
  adb shell input text "Lisb"
  wait_for "native:Pins" || return 1
  report blog-search
  tap "native:Lisbon2" && wait_for "native:Back" || return 1
  adb shell input keyevent BACK
  wait_for "native:Pin details" && tap "native:Search" && wait_for "native:Close search" || return 1
  adb shell input text "Monac"
  # Places come from a service of others, whose bad day must not fail this check.
  if wait_for "native:Places"; then
    tap "native:Monaco" && wait_for "native:Close place" || return 1
    sleep 5
    report blog-search-place
    tap "native:Close place" && wait_for "native:Fit pins" && tap "native:Fit pins" || return 1
  else
    echo "The place search gave no answer, so no place was opened from the blog."
    tap "native:Close search" && wait_for "native:Pin details" && tap "native:Map" || return 1
  fi
  wait_for "native:Tag filters" || return 1
  echo "Searched from the blog and opened a pin and a place."
}

# Drags a finger across the screen, between two heights given in tenths of the screen ("7 3"
# scrolls a list on), and optionally between two widths.
drag() {
  local size width height
  size=$(adb shell wm size | tr -d '\r' | sed -n 's/.*: \([0-9]*\)x\([0-9]*\)$/\1 \2/p' | tail -1)
  width=${size% *}
  height=${size#* }
  adb shell input swipe $((width * ${3:-5} / 10)) $((height * $1 / 10)) $((width * ${4:-5} / 10)) $((height * $2 / 10)) 400
  sleep 2
}

# Drags the screen, from and to a tenth of its height, until a text is on it.
scroll_to() {
  for _ in 1 2 3 4 5 6; do
    sleep 2
    if reread_screen; then
      if python3 "$here/android-screen.py" has "$out/screen.xml" "$1"; then return 0; fi
    fi
    drag "$2" "$3"
  done
  echo "\"$1\" was not found by scrolling."
  return 1
}

# Moves the pin of the open form a little on the map and waits for the web app to name the place.
pin_move() {
  # The rows after the tags may be below the screen's edge.
  scroll_to "native:Move pin" 7 4 && tap "native:Move pin" && wait_for "native:Move pin here" || return 1
  sleep 5
  drag 5 4 5 3
  report pin-move
  tap "native:Move pin here" && wait_for "native:Edit pin" || return 1
  if ! adb logcat -d -s CuroliaEdit | grep -q "Pin moved"; then
    echo "The pin was not moved."
    return 1
  fi
  echo "Moved a pin on the native map and had the web app name its new place."
}

# Chooses a shorter name for the place of the open form's pin. The names come from a service on the
# internet, so the check goes on without them when it did not answer.
pin_place_name() {
  scroll_to "native:Place name" 7 4 && tap "native:Place name" || return 1
  sleep 3
  reread_screen || return 1
  if ! python3 "$here/android-screen.py" has "$out/screen.xml" "native:Portugal"; then
    report pin-place-name
    echo "No names to choose from for the pin's place; going on without."
    return 0
  fi
  report pin-place-name
  tap "native:Portugal" || return 1
  sleep 2
  reread_screen || return 1
  python3 "$here/android-screen.py" has "$out/screen.xml" "native:Portugal" || {
    echo "The chosen name of the place is not on the form."
    return 1
  }
  echo "Chose a shorter name for the pin's place."
}

# Adds a link to the pin of the open form, which the web app reads the page of, and removes it.
pin_links() {
  scroll_to "native:Where to eat tarts" 7 4 && scroll_to "native:Add a link" 7 4 && tap "native:Add a link" || return 1
  sleep 1
  adb shell input text "example.org"
  sleep 1
  wait_for "native:Add" && tap "native:Add" && wait_for "native:Remove example.org" || return 1
  report pin-link
  tap "native:Remove example.org" || return 1
  sleep 6
  reread_screen || return 1
  if python3 "$here/android-screen.py" has "$out/screen.xml" "native:Remove example.org"; then
    echo "The removed link is still on the form."
    return 1
  fi
  echo "Added a link on the native form, which the web app read the page of, and removed it."
}

# Changes the open pin's title on the screen Android draws itself and sees the pin's page show it.
pin_edit() {
  tap "native:Edit" && wait_for "native:Edit pin" && wait_for "native:Save" || return 1
  report pin-edit
  pin_move || return 1
  pin_place_name || return 1
  pin_links || return 1
  # Back to the start of the form, where the title is. With photos it is more than one screen up.
  scroll_to "native:Lisbon" 3 8 || return 1
  # The title may only just be in view, under the bar at the top: go on to the form's start.
  drag 3 8
  # Reads the screen again, so that the tap goes where the title is now.
  wait_for "native:Lisbon" && tap "native:Lisbon" || return 1
  sleep 1
  adb shell input keyevent KEYCODE_MOVE_END
  adb shell input text "2"
  sleep 1
  # The back button hides the keyboard first, then asks before it drops the new title.
  adb shell input keyevent BACK
  sleep 1
  adb shell input keyevent BACK
  wait_for "native:Discard your changes?" || return 1
  report pin-edit-discard
  tap "native:Keep editing" && wait_for "native:Lisbon2" || return 1
  # The moved pin has a place under its title, which pushes the link off the screen's end.
  tap "native:Save" && wait_for "native:Lisbon2" && wait_for "native:The tram" || return 1
  report pin-edited
  echo "Changed a pin's title on the native screen and saw the pin's page show it."
}

# Deletes a seeded pin from the native form and sees that the gallery no longer has it.
pin_delete() {
  tap "native:Gallery" && scroll_to "native:Vatican" 7 4 || return 1
  tap "native:Vatican" && wait_for "native:Edit" || return 1
  tap "native:Edit" && wait_for "native:Edit pin" || return 1
  # The button is at the end of the form, which may be below the screen's edge.
  scroll_to "native:Delete pin" 7 4 && tap "native:Delete pin" && wait_for "native:Delete pin?" || return 1
  report pin-delete
  tap "native:Delete pin" && wait_for "native:Tag filters" || return 1
  tap "native:Gallery" && wait_for "native:Gallery" && scroll_to "native:Rome" 4 7 || return 1
  if python3 "$here/android-screen.py" has "$out/screen.xml" "native:Vatican"; then
    echo "The deleted pin is still in the gallery."
    return 1
  fi
  report pin-deleted
  tap "native:Map" && wait_for "native:Tag filters" || return 1
  echo "Deleted a pin on the native form and saw the gallery without it."
}

# Chooses the newest picture on the device for the open pin, in Android's photo picker, which opens
# from the form. The picker is Android's own, so its words differ between versions of Android.
pick_photo() {
  scroll_to "native:Add photos" 7 4 && tap "native:Add photos" || return 1
  wait_for "native:Photo taken*" || {
    report photo-picker
    return 1
  }
  tap "native:Photo taken*" || return 1
  sleep 3
  reread_screen || true
  report photo-picker
  local confirm
  for confirm in "native:Add (1)" "native:Add" "native:Done" "native:Done (1)" ""; do
    if [ -z "$confirm" ]; then
      echo "Found no button that confirms the chosen photo."
      return 1
    fi
    if python3 "$here/android-screen.py" has "$out/screen.xml" "$confirm"; then break; fi
  done
  tap "$confirm"
}

# Waits until the form has said this in the device's log at least so many times.
pin_form_did() {
  for _ in $(seq 1 15); do
    sleep 4
    if [ "$(adb logcat -d -s CuroliaEdit | grep -c "$1")" -ge "${2:-1}" ]; then
      # The form reads the photos again before the next change can be made.
      sleep 4
      return 0
    fi
  done
  echo "The form did not say \"$1\"."
  return 1
}

# Chooses something from the menu of one of the photos on the form.
photo_menu() {
  scroll_to "native:Options for photo $1" 4 6 && tap "native:Options for photo $1" && wait_for "native:$2" || return 1
  if [ -n "${3:-}" ]; then report "$3"; fi
  tap "native:$2"
}

# Puts a picture on the device, adds it to the open pin twice, drags the first photo to the place of
# the second, makes one the map's cover, and removes both again.
pin_photos() {
  if ! command -v convert > /dev/null; then
    echo "No photo to add: ImageMagick's convert is not installed."
    return 1
  fi
  convert -size 800x600 gradient:orange-navy "$out/curolia-photo.jpg"
  adb push "$out/curolia-photo.jpg" /sdcard/Pictures/curolia-photo.jpg > /dev/null
  adb shell content call --method scan_volume --uri content://media --arg external_primary > /dev/null 2>&1 || true
  sleep 5
  pick_photo && pin_form_did "Photo added" 1 || return 1
  pick_photo && pin_form_did "Photo added" 2 || return 1
  scroll_to "native:Drag photo 2 to reorder" 4 6 || return 1
  report pin-photo
  local from to
  from=$(python3 "$here/android-screen.py" point "$out/screen.xml" "native:Drag photo 1 to reorder") || return 1
  to=$(python3 "$here/android-screen.py" point "$out/screen.xml" "native:Drag photo 2 to reorder") || return 1
  # shellcheck disable=SC2086
  adb shell input swipe $from $to 1500
  pin_form_did "Photos reordered" || return 1
  photo_menu 2 "Use as map cover" pin-photo-menu && pin_form_did "Map cover chosen" || return 1
  wait_for "native:Map cover" || return 1
  report pin-photo-map-cover
  photo_menu 1 "Remove photo" && pin_form_did "Photo removed" 1 || return 1
  photo_menu 1 "Remove photo" && pin_form_did "Photo removed" 2 || return 1
  echo "Added two photos to a pin with Android's photo picker, dragged one to another place, made one the map's cover and removed them again."
}

# Opens the timeline below the native map, chooses a pin on it and opens that pin's page.
map_timeline() {
  wait_for "native:Timeline" && tap "native:Timeline" && wait_for "native:March 2026" || return 1
  report timeline
  # A pin chosen on the timeline opens its sheet over it, and the sheet's handle the pin's page.
  tap "native:Rome" && wait_for "native:Open pin" || return 1
  sleep 2
  report timeline-pin
  tap "native:Open pin" && wait_for "native:Back" || return 1
  adb shell input keyevent BACK
  wait_for "native:Open pin" || return 1
  # Android's back button closes the sheet and leaves the timeline open.
  adb shell input keyevent BACK
  sleep 2
  reread_screen || return 1
  if python3 "$here/android-screen.py" has "$out/screen.xml" "native:Open pin"; then
    echo "The pin's sheet did not close."
    return 1
  fi
  wait_for "native:March 2026" || return 1
  # The phone remembers that it is open.
  adb shell am force-stop "$package"
  adb shell am start -W -n "$package/.MainActivity" > /dev/null
  wait_for "native:March 2026" || return 1
  sleep 8
  report timeline-restarted
  tap "native:Timeline" || return 1
  sleep 3
  reread_screen || return 1
  if python3 "$here/android-screen.py" has "$out/screen.xml" "native:March 2026"; then
    echo "The timeline did not close."
    return 1
  fi
  echo "Opened the timeline below the native map, chose a pin on it, opened its page, and found it still open after a restart."
}

# Holds a finger on a pin's marker, which opens its menu, and moves the marker from there. The
# search opens the pin's sheet first, because the map then puts the pin in the middle of what the
# sheet leaves free: a quarter of the screen from the top.
marker_menu() {
  local width height part before
  wait_for "native:Search" && tap "native:Search" && wait_for "native:Close search" || return 1
  adb shell input text "Lisb"
  # The journey has renamed the pin by now.
  wait_for "native:Pins" && tap "native:Lisbon2" && wait_for "native:Open pin" || return 1
  sleep 2
  IFS=x read -r width height <<< "$(adb shell wm size | tail -1 | grep -o '[0-9]*x[0-9]*')"
  before=$(adb logcat -d -s CuroliaMap | grep -c "Long press on the map" || true)
  for part in 25 24 26; do
    adb shell input swipe $((width / 2)) $((height * part / 100)) $((width / 2)) $((height * part / 100)) 1200
    sleep 2
    adb logcat -d -s CuroliaMap | grep -q "Long press on a marker" && break
    # Beside the marker, the press starts a new pin instead.
    if [ "$(adb logcat -d -s CuroliaMap | grep -c "Long press on the map" || true)" != "$before" ]; then break; fi
  done
  if ! adb logcat -d -s CuroliaMap | grep -q "Long press on a marker"; then
    echo "A long press on the pin's marker did not open its menu."
    report marker-menu-missing
    return 1
  fi
  wait_for "native:Move marker" && wait_for "native:Set tags" && wait_for "native:Remove" || return 1
  report marker-menu
  tap "native:Move marker" && wait_for "native:Move pin here" || return 1
  report marker-move
  tap "native:Move pin here" || return 1
  for _ in 1 2 3 4 5 6 7 8; do
    sleep 2
    adb logcat -d -s CuroliaMap | grep -q "Marker moved" && break
  done
  if ! adb logcat -d -s CuroliaMap | grep -q "Marker moved"; then
    echo "The marker was not moved."
    return 1
  fi
  wait_for "native:Tag filters" || return 1
  echo "Opened a marker's menu with a long press and moved the marker from it."
}

# Holds a finger on a free part of the native map until the new pin's marker stands there.
long_press() {
  local width height part
  IFS=x read -r width height <<< "$(adb shell wm size | tail -1 | grep -o '[0-9]*x[0-9]*')"
  # A marker may be in the way, and on a marker a long press does nothing.
  for part in 30 40 50; do
    adb shell input swipe $((width * 30 / 100)) $((height * part / 100)) $((width * 30 / 100)) $((height * part / 100)) 1200
    sleep 2
    adb logcat -d -s CuroliaMap | grep -q "Long press on the map" && return 0
  done
  echo "A long press on the map did not start a new pin."
  return 1
}

# Adds a pin on the native map and sees the native form open for it: first looks at the button,
# then holds a finger on the map.
pin_add() {
  tap "native:Add pin" && wait_for "native:Add pin here" || return 1
  tap "native:Cancel" && wait_for "native:Add pin" || return 1
  report before-long-press
  long_press && wait_for "native:Add pin here" || return 1
  report pin-add
  tap "native:Add pin here" && wait_for "native:Edit pin" && wait_for "native:Save" || return 1
  if ! adb logcat -d -s CuroliaMap | grep -q "Pin added"; then
    echo "The pin was not added."
    return 1
  fi
  report pin-added
  pin_photos || return 1
  adb shell input keyevent BACK
  wait_for "native:Tag filters" || return 1
  echo "Added a pin on the native map and had the web app make it and name its place."
}

# Opens the seeded pin's own page, which Android draws itself, and waits for its photo.
pin_page() {
  wait_for "native:Search" && tap "native:Search" && wait_for "native:Close search" || return 1
  adb shell input text "Lisb"
  wait_for "native:Pins" && tap "native:Lisbon" && wait_for "native:Open pin" || return 1
  tap "native:Open pin" && wait_for "native:Back" || return 1
  for _ in $(seq 1 6); do
    sleep 5
    adb logcat -d -s CuroliaPin | grep -q "Photo shown" && break
  done
  report pin-page
  # Two seeded pins have a day, so the trip's line of dots is drawn.
  wait_for "native:Trip timeline" && wait_for "native:Where to eat tarts" || return 1
  if ! adb logcat -d -s CuroliaPin | grep -q "Photo shown"; then
    echo "Messages from the pin's page:"
    adb logcat -d -s CuroliaPin | tail -5 | sed 's/^/  /'
    echo "The pin's page did not show its photo."
    return 1
  fi
  pin_edit || return 1
  # The photo over the whole screen; the back button closes it before it leaves the pin.
  tap "native:Photo" && wait_for "native:Close photo" || return 1
  report photo-viewer
  adb shell input keyevent BACK
  wait_for "native:The tram" || return 1
  # Rome is the pin before Lisbon in the order of days.
  # A swipe to the right over the cover photo, which does not scroll sideways itself.
  drag 2 2 2 8 && wait_for "native:2 March 2026" || return 1
  report pin-neighbor
  # And a swipe to the left leads to Lisbon again.
  drag 5 5 8 2 && wait_for "native:The tram" || return 1
  # Pulling the page down from its top goes back to the sheet on the map, as the back button does.
  drag 3 8
  wait_for "native:Open pin" || return 1
  report pin-pulled-down
  echo "Opened a pin's page with its text, photo and link, looked at the photo, went to the pin before it, and pulled the page down to go back to the map."
}

# Closes the open pin's sheet with a tap on the map beside the markers: the sea west of Lisbon.
close_sheet() {
  local size
  size=$(adb shell wm size | tr -d '\r' | sed -n 's/.*: \([0-9]*\)x\([0-9]*\)$/\1 \2/p' | tail -1)
  adb shell input tap $((${size% *} * 10 / 100)) $((${size#* } * 40 / 100))
  wait_for "native:Tag filters" || {
    echo "A tap on the map did not close the pin's sheet."
    return 1
  }
  echo "Closed the pin's sheet with a tap on the map."
}

# Searches the native map for a seeded pin and opens it from the results.
map_search() {
  wait_for "native:Search" && tap "native:Search" && wait_for "native:Close search" || return 1
  adb shell input text "Lisb"
  wait_for "native:Pins" || return 1
  report search
  tap "native:Lisbon" && wait_for "native:Open pin" || return 1
  report pin-sheet
  adb shell input keyevent BACK
  sleep 3
  # The search also finds what the app can do: "Noti" finds the notifications.
  wait_for "native:Search" && tap "native:Search" && wait_for "native:Actions" || return 1
  report search-start
  adb shell input text "Noti"
  wait_for "native:Notifications" || return 1
  report search-action
  tap "native:Notifications" && wait_for "native:Nothing here yet." || return 1
  adb shell input keyevent BACK
  wait_for "native:Search" || return 1
  echo "Found a pin with the search and opened it, and opened the notifications from the search."
}

# Holds the work the native map did on this journey against apps/mobile/map-budgets.json.
map_speed() {
  adb logcat -d -s CuroliaMap > "$out/map.log"
  echo "The native map's counters on this journey:"
  python3 "$here/android-map-budgets.py" "$out/map.log" "$here/../map-budgets.json" || {
    echo "The native map did more work than its limits allow."
    return 1
  }
}

# Asks the native map for the phone's position, which the emulator is told first.
map_location() {
  adb emu geo fix 12.4964 41.9028 > /dev/null
  if [ "$(adb shell getprop ro.build.version.sdk | tr -d '\r')" -ge 37 ]; then
    system_location
    return
  fi
  wait_for "native:My location" && tap "native:My location" || return 1
  wait_for "While using the app" && tap "While using the app" || return 1
  # The emulator may need a moment before it has a position to give, so ask a few times.
  for _ in $(seq 1 6); do
    sleep 15
    if adb logcat -d -s CuroliaMap | grep -q "Showing the phone's own position"; then
      report own-location
      echo "Showed the phone's own position on the map."
      return 0
    fi
    adb emu geo fix 12.4964 41.9028 > /dev/null
    wait_for "native:My location" && tap "native:My location"
  done
  echo "What Android knows about the phone's position:"
  adb shell dumpsys location | grep -i -m 12 "last location\|provider \[\|enabled" | sed 's/^/  /'
  echo "The map did not get the phone's position."
  return 1
}

# The button Android 17 draws itself. It is not in the screen's text, so this taps the place below
# "Fit pins" where it stands. The first tap asks for the permission, the next ones only locate.
system_location() {
  local x y step times
  reread_screen && wait_for "native:Fit pins" || return 1
  read -r x y < <(python3 "$here/android-screen.py" point "$out/screen.xml" "native:Fit pins")
  step=$(($(adb shell wm density | tail -1 | tr -dc 0-9) * 52 / 160))
  report location-button
  for times in 1 2 3; do
    adb emu geo fix 12.4964 41.9028 > /dev/null
    adb shell input tap "$x" "$((y + step))"
    if [ "$times" = 1 ]; then
      sleep 3
      # Android ignores a tap when it is not sure that the person sees the whole button.
      if adb logcat -d | grep -q "ui state not trusted"; then break; fi
      wait_for "Allow" || break
      report location-asked
      tap "Allow"
    fi
    if ! located "$times"; then break; fi
    # A sheet must cover the button, and the button must work again after it.
    wait_for "native:My map" && tap "native:My map" && wait_for "native:Maps" || return 1
    report location-covered
    adb shell input keyevent BACK
    wait_for "native:Fit pins" || return 1
    sleep 2
  done
  if [ "$(adb logcat -d -s CuroliaMap | grep -c "Showing the phone's own position")" -ge 3 ]; then
    report own-location
    echo "Showed the phone's own position on the map, three times."
    return 0
  fi
  echo "Android's location button did not work at tap $times:"
  adb logcat -d | grep -E " LocationButton| CuroliaMap" | cut -c1-250 | tail -40
  return 1
}

# Waits until the map has shown the phone's position this many times.
located() {
  for _ in $(seq 1 10); do
    [ "$(adb logcat -d -s CuroliaMap | grep -c "Showing the phone's own position")" -ge "$1" ] && return 0
    sleep 3
  done
  return 1
}

# Opens notifications from the account menu and goes back to the map.
native_screen() {
  local native="native:Nothing here yet."
  tap "native:Account" && wait_for "native:Notifications" || return 1
  tap "native:Notifications" && wait_for "$native" || return 1
  report native-screen
  adb shell input keyevent BACK
  sleep 3
  reread_screen || return 1
  if python3 "$here/android-screen.py" has "$out/screen.xml" "$native"; then
    echo "The native screen is still there after going back."
    return 1
  fi
  echo "Opened the native notifications screen with the shared sign-in, and went back."
}

adb wait-for-device
adb install -r "$apk"
adb logcat -c
# An emulator that has just started is busy for a while, and Android then says that the app is not
# responding. So the app waits until the device has settled, for at most two minutes. The load is
# an average over a minute, so the device is calm once that is clearly on its way down.
peak=0
for _ in $(seq 1 24); do
  load=$(adb shell cat /proc/loadavg 2> /dev/null | grep -o '^[0-9]*' || true)
  echo "The device's load is ${load:-unknown}."
  load=${load:-0}
  if [ "$load" -gt "$peak" ]; then peak=$load; fi
  if [ "$load" -lt 6 ] || [ "$load" -le $((peak - 5)) ]; then break; fi
  sleep 5
done
adb shell am start -W -n "$package/.MainActivity" &
start=$!
# What the person sees while the app opens: one logo, then the first screen. Only at this first
# start, because after a restart Android first shows a picture it kept of the last screen.
for picture in 1 2 3 4 5 6 7 8; do
  adb exec-out screencap -p > "$out/opening-$picture.png"
  sleep 1
done
wait "$start"

# The app opens on the welcome page, which offers to log in.
if wait_for "Log in"; then
  report first-screen
  echo "The app started and shows its first screen."
  if [ "${ANDROID_SMOKE_SIGN_UP:-}" = "1" ]; then
    sign_up || status=1
  fi
else
  status=1
fi

report screen
# Keep the session out of the saved log. Reading a long log can break off halfway, so it gets
# three tries.
log_read=
for _ in 1 2 3; do
  if adb logcat -d | grep -v refresh_token > "$out/logcat.txt"; then
    log_read=1
    break
  fi
  echo "Reading the device's log broke off after $(wc -l < "$out/logcat.txt") lines."
  sleep 2
done
if [ -z "$log_read" ]; then
  echo "The device's log could not be read."
  status=1
fi

# The line after "FATAL EXCEPTION" names the process. Other processes can crash too,
# such as uiautomator, which reads the text on screen.
if grep -A 1 "FATAL EXCEPTION" "$out/logcat.txt" | grep -q "Process: com.curolia.app"; then
  echo "The app crashed:"
  grep -A 25 "FATAL EXCEPTION" "$out/logcat.txt" | head -60
  status=1
fi
# Android's reason for saying "Curolia isn't responding", and how busy the device was.
if grep -q "ANR in $package" "$out/logcat.txt"; then
  echo "The app did not respond in time:"
  grep -A 12 "ANR in $package" "$out/logcat.txt" | head -40
  grep -E "InputDispatcher|Choreographer: Skipped|CuroliaLaunch|Displayed $package" "$out/logcat.txt" | tail -30 || true
fi
# What the native map says about itself, and MapLibre's warnings.
if grep -qE "CuroliaMap| [WE] Mbgl" "$out/logcat.txt"; then
  echo "Messages from the native map:"
  grep -E "CuroliaMap| [WE] Mbgl" "$out/logcat.txt" | grep -v access_token | tail -40
fi
# Why a native screen could not load what it shows.
if grep -q "W CuroliaPin" "$out/logcat.txt"; then
  echo "Warnings from the native pin page:"
  grep "W CuroliaPin" "$out/logcat.txt" | grep -v access_token | tail -10
fi
if ! adb shell pidof "$package" > /dev/null; then
  echo "The app is not running any more."
  status=1
fi
exit "$status"
