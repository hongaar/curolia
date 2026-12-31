#!/usr/bin/env bash
# Installs Android's command-line tools where there is no Android Studio (a container, a CI machine)
# and accepts the SDK licenses. Gradle downloads the platform and build tools it needs by itself.
#
#   source <(apps/mobile/scripts/setup-android-sdk.sh)   # also sets ANDROID_HOME in this shell
set -euo pipefail

sdk=${ANDROID_HOME:-$HOME/android-sdk}
tools="$sdk/cmdline-tools/latest"

if [ ! -x "$tools/bin/sdkmanager" ]; then
  index=https://dl.google.com/android/repository
  zip=$(curl -fsS "$index/repository2-3.xml" |
    grep -o 'commandlinetools-linux-[0-9]*_latest.zip' | sort -t- -k3 -n -u | tail -1)
  tmp=$(mktemp -d)
  curl -fsS -o "$tmp/tools.zip" "$index/$zip"
  unzip -q "$tmp/tools.zip" -d "$tmp"
  mkdir -p "$sdk/cmdline-tools"
  mv "$tmp/cmdline-tools" "$tools"
  rm -rf "$tmp"
fi

yes | "$tools/bin/sdkmanager" --licenses > /dev/null 2>&1 || true
"$tools/bin/sdkmanager" platform-tools > /dev/null

echo "export ANDROID_HOME=$sdk"
echo "export PATH=\$PATH:$sdk/platform-tools"
