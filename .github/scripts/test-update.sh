#!/usr/bin/env bash
set -euo pipefail
pkg=com.gexor.runtime
# The Keystore suite used debug-signed packages. Start the update test with the older release.
adb uninstall "$pkg"
adb install "$RUNNER_TEMP/older-signed.apk"
adb shell am start -W -n "$pkg/.MainActivity"
# An in-place replacement preserves the original package install timestamp.
adb shell dumpsys package "$pkg" > "$RUNNER_TEMP/package-before"
before=$(sed -n 's/^ *firstInstallTime=//p' "$RUNNER_TEMP/package-before" | head -1)
test -n "$before"
sleep 2
adb install -r dist/GEXOR-Update.apk
adb shell dumpsys package "$pkg" > "$RUNNER_TEMP/package-after"
after=$(sed -n 's/^ *firstInstallTime=//p' "$RUNNER_TEMP/package-after" | head -1)
test "$before" = "$after"
grep -F "versionCode=$((100 + GITHUB_RUN_NUMBER)) " "$RUNNER_TEMP/package-after"
adb shell am start -W -n "$pkg/.MainActivity"
