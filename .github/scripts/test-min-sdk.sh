#!/usr/bin/env bash
set -euo pipefail
pkg=com.gexor.runtime
test "$(adb shell getprop ro.build.version.sdk | tr -d '\r')" = 26
adb install -r dist/GEXOR-Update.apk
adb shell am start -W -n "$pkg/.MainActivity"
for attempt in {1..20}; do
    adb shell uiautomator dump /sdcard/gexor-api26.xml >/dev/null 2>&1 || continue
    ui=$(adb shell cat /sdcard/gexor-api26.xml)
    # Verify the redesigned welcome screen, actual composer, offline status and live process.
    if grep -F 'text="Welcome."' <<< "$ui" >/dev/null &&
       grep -F 'Offline demo · No external AI' <<< "$ui" >/dev/null &&
       { grep -F 'Ask anything…' <<< "$ui" >/dev/null || grep -F 'content-desc="Message"' <<< "$ui" >/dev/null; } &&
       adb shell pidof "$pkg" >/dev/null; then
        echo 'API 26 reached the V1.0.2 welcome screen and composer.'
        exit 0
    fi
    sleep 1
done
echo 'API 26 did not reach the V1.0.2 welcome screen and composer' >&2
# Fresh install only: no user credentials or conversations exist in this fixture.
adb shell cat /sdcard/gexor-api26.xml >&2 || true
adb shell logcat -d -s AndroidRuntime:E '*:S' >&2 || true
exit 1
