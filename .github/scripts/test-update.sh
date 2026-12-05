#!/usr/bin/env bash
set -euo pipefail
pkg=com.gexor.runtime
dir="/data/user/0/$pkg"
adb uninstall "$pkg"
adb install "$RUNNER_TEMP/older-signed.apk"
adb root
adb wait-for-device
if [[ -n "${PUBLISHED_BUILD:-}" && "${DISTRIBUTE:-}" == true ]]; then
    python3 .github/scripts/test-live-update.py "$PUBLISHED_BUILD"
fi
python3 .github/scripts/test-live-update.py seed
python3 .github/scripts/test-live-update.py seed-history
for attempt in {1..20}; do
    if adb shell test -s "$dir/no_backup/report-credential"; then break; fi
    sleep 1
done
adb shell am force-stop "$pkg"
snapshot() {
    adb shell "cd '$dir' && sha256sum shared_prefs/appearance.xml shared_prefs/report-sync.xml no_backup/report-credential no_backup/gemini-credential"
    adb shell "cd '$dir' && find no_backup -type f -exec sha256sum {} \\; | sort"
}
snapshot > "$RUNNER_TEMP/data-before"
grep -Eq 'p4-events.txt|event-queue/' "$RUNNER_TEMP/data-before"
adb shell cat "$dir/shared_prefs/report-sync.xml" | grep -F 'name="enabled" value="true"'
adb shell cat "$dir/shared_prefs/appearance.xml" | grep -F 'DARK'
adb shell dumpsys package "$pkg" > "$RUNNER_TEMP/package-before"
before=$(sed -n 's/^ *firstInstallTime=//p' "$RUNNER_TEMP/package-before" | head -1)
test -n "$before"
adb install -r dist/GEXOR-Update.apk
snapshot > "$RUNNER_TEMP/data-after"
cmp "$RUNNER_TEMP/data-before" "$RUNNER_TEMP/data-after"
adb shell dumpsys package "$pkg" > "$RUNNER_TEMP/package-after"
after=$(sed -n 's/^ *firstInstallTime=//p' "$RUNNER_TEMP/package-after" | head -1)
test "$before" = "$after"
grep -F "versionCode=$((100 + GITHUB_RUN_NUMBER)) " "$RUNNER_TEMP/package-after"
adb shell am start -W -n "$pkg/.MainActivity"
adb shell test -s "$dir/no_backup/report-credential"
python3 .github/scripts/test-live-update.py verify
# Verify the newly installed package labels its own events, rather than the previous release.
code=$((100 + GITHUB_RUN_NUMBER))
for attempt in {1..20}; do
    if adb shell "grep -F 'build=$code version=' '$dir/no_backup/event-queue/build-$code.log'" >/dev/null 2>&1; then break; fi
    sleep 1
done
adb shell "grep -F 'build=$code version=' '$dir/no_backup/event-queue/build-$code.log'" >/dev/null
echo "New runtime events carry installed build $code."
echo "In-place upgrade preserved pending event files, theme, report configuration and encrypted token."

python3 .github/scripts/test-ui-regression.py
