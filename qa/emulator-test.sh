#!/usr/bin/env bash
set -euo pipefail
APK=app/build/outputs/apk/debug/app-debug.apk
PKG=com.sync30.converter.test.v3
adb install -r "$APK"
adb logcat -c
adb shell am start -W -n "$PKG/com.sync30.converter.MainActivity" --ez sync30_selftest true
for i in $(seq 1 180); do
  adb logcat -d -s Sync30QA:I AndroidRuntime:E > qa-logcat.txt
  if grep -q 'FINAL PASS=' qa-logcat.txt; then break; fi
  if grep -q 'FATAL EXCEPTION' qa-logcat.txt; then cat qa-logcat.txt; exit 1; fi
  sleep 2
done
cat qa-logcat.txt
grep -E 'PASS |FAIL |FINAL ' qa-logcat.txt > qa-results.txt || true
grep -qE 'FINAL PASS=[1-9][0-9]+ FAIL=0([^0-9]|$)' qa-logcat.txt
