#!/usr/bin/env bash
set -euo pipefail
pkg=com.gexor.runtime
# The Keystore suite used debug-signed packages. Start the update test with the older release.
adb uninstall "$pkg"
adb install "$RUNNER_TEMP/older-signed.apk"
adb shell am start -W -n "$pkg/.MainActivity"
# The AOSP CI emulator permits root reads. Capture actual GEXOR diagnostics before updating.
adb root
adb wait-for-device
journal="/data/user/0/$pkg/no_backup/p4-events.txt"
for attempt in {1..20}; do
    if adb shell test -s "$journal"; then break; fi
    sleep 1
done
adb shell am force-stop "$pkg"
adb exec-out cat "$journal" > "$RUNNER_TEMP/events-before"
grep -q 'activity_start' "$RUNNER_TEMP/events-before"
# Exercise the real download and Android installer before replacing with this CI candidate.
if [[ -n "${PUBLISHED_BUILD:-}" && "${DISTRIBUTE:-}" == true ]]; then
    python3 .github/scripts/test-live-update.py "$PUBLISHED_BUILD"
    adb shell am force-stop "$pkg"
    adb exec-out cat "$journal" > "$RUNNER_TEMP/events-before"
fi
# An in-place replacement preserves the original package install timestamp.
adb shell dumpsys package "$pkg" > "$RUNNER_TEMP/package-before"
before=$(sed -n 's/^ *firstInstallTime=//p' "$RUNNER_TEMP/package-before" | head -1)
test -n "$before"
sleep 2
adb install -r dist/GEXOR-Update.apk
adb shell dumpsys package "$pkg" > "$RUNNER_TEMP/package-after"
after=$(sed -n 's/^ *firstInstallTime=//p' "$RUNNER_TEMP/package-after" | head -1)
test "$before" = "$after"
adb exec-out cat "$journal" > "$RUNNER_TEMP/events-after"
cmp "$RUNNER_TEMP/events-before" "$RUNNER_TEMP/events-after"
grep -F "versionCode=$((100 + GITHUB_RUN_NUMBER)) " "$RUNNER_TEMP/package-after"
adb shell am start -W -n "$pkg/.MainActivity"
