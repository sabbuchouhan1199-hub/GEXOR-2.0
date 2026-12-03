#!/usr/bin/env bash
set -euo pipefail
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
report="$RUNNER_TEMP/gexor-instrumentation.txt"
adb shell am instrument -w com.gexor.runtime.test/androidx.test.runner.AndroidJUnitRunner | tee "$report"
# am instrument can exit zero for a failed or empty suite.
grep -Eq '^OK \([1-9][0-9]* tests?\)[[:space:]]*$' "$report"
