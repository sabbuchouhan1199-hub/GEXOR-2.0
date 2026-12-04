#!/usr/bin/env bash
set -euo pipefail
test "$(adb shell getprop ro.build.version.sdk | tr -d '\r')" = 26
adb install -r dist/GEXOR-Update.apk
adb shell am start -W -n com.gexor.runtime/.MainActivity
for attempt in {1..20}; do
    adb shell uiautomator dump /sdcard/gexor-api26.xml >/dev/null 2>&1 || continue
    if adb shell cat /sdcard/gexor-api26.xml | grep -F 'Write your first message' >/dev/null; then exit 0; fi
    sleep 1
done
echo 'API 26 did not reach Welcome' >&2
exit 1
