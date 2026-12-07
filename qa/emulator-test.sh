#!/usr/bin/env bash
set -eEuo pipefail
on_error() {
  local failed_status=$?
  echo "QA failed at line $1 (exit $failed_status)" >&2
  mkdir -p play-screens
  cp /tmp/sync30-qa.xml play-screens/last-ui.xml 2>/dev/null || true
  adb exec-out screencap -p > play-screens/failed-screen.png || true
  adb logcat -d -s AndroidRuntime:E Sync30QA:I > qa-logcat.txt || true
  adb logcat -b all -d -t 2500 > play-screens/system-log.txt || true
  adb shell dumpsys activity activities > play-screens/activities.txt || true
  adb shell sm list-volumes all || true
  adb shell dumpsys window | grep -E 'mCurrentFocus|mFocusedApp' || true
  exit "$failed_status"
}
trap 'on_error $LINENO' ERR
APK=${QA_APK:-app/build/outputs/apk/debug/app-debug.apk}
PKG=${QA_PACKAGE:-com.sync30.converter.test.v4}
if [[ "$PKG" == com.sync30.converter ]]; then
  [[ "$(adb shell getconf PAGE_SIZE | tr -d '\r')" == 16384 ]]
  mkdir -p play-screens
  adb shell input keyevent KEYCODE_WAKEUP
  adb shell wm dismiss-keyguard
  adb shell input keyevent 82
  adb shell settings put global device_provisioned 1
  adb shell settings put secure user_setup_complete 1
  adb shell wm size 1080x1920
  adb shell wm density 360
  for attempt in $(seq 1 45); do
    unlocked=$(adb shell cmd user is-user-unlocked "$(adb shell am get-current-user | tr -d '\r')" | tr -d '\r')
    if [[ "$unlocked" == true ]] && adb shell sm list-volumes all | grep -Eq 'emulated.*mounted'; then
      break
    fi
    sleep 2
  done
  adb shell sm list-volumes all
  adb shell cmd user list
  # Seed the real picker through MediaStore on devices with scoped storage.
  adb shell content insert --uri content://media/external_primary/images/media \
      --bind _display_name:s:illustration.png --bind mime_type:s:image/png \
      --bind relative_path:s:Pictures/ >/dev/null || true
  sample_id=$(adb shell content query --uri content://media/external_primary/images/media --projection _id:_display_name \
      | sed -n 's/.*_id=\([0-9]*\).*illustration.png.*/\1/p' | head -1) || true
  if [[ -n "$sample_id" ]]; then
    adb shell -T content write --uri "content://media/external_primary/images/media/$sample_id" < qa/illustration.png || true
  fi
fi
capture() {
  if [[ "$PKG" == com.sync30.converter ]]; then
    adb exec-out screencap -p > "play-screens/$1.png"
  fi
}
adb install -r "$APK"
adb logcat -c
dump_ui() { adb shell uiautomator dump /data/local/tmp/sync30-qa.xml >/dev/null; adb pull /data/local/tmp/sync30-qa.xml /tmp/sync30-qa.xml >/dev/null; }
tap_label() {
  local label="$1"
  local pos
  pos=$(python3 - "$label" <<'PY'
import sys,re,xml.etree.ElementTree as ET
root=ET.parse('/tmp/sync30-qa.xml').getroot()
for n in root.iter('node'):
 if sys.argv[1] in (n.attrib.get('text'),n.attrib.get('content-desc')):
  x1,y1,x2,y2=map(int,re.findall(r'\d+',n.attrib['bounds']))
  print((x1+x2)//2,(y1+y2)//2); break
else: raise SystemExit('Missing UI label: '+sys.argv[1])
PY
)
  adb shell input tap $pos
  sleep 1
}
# First boot (and a resolution change) can briefly bring the Android launcher back
# after am start reports success. Verify the actual app window before doing any QA.
for attempt in $(seq 1 8); do
  adb shell wm dismiss-keyguard
  adb shell am start -W -n "$PKG/com.sync30.converter.MainActivity"
  sleep 2
  dump_ui
  if grep -q 'Convertisseur classique' /tmp/sync30-qa.xml; then break; fi
  adb shell dumpsys activity activities | grep -E 'topResumedActivity|mResumedActivity' | head -3 || true
  if adb logcat -b crash -d | grep -q "Process: $PKG"; then
    adb logcat -b crash -d
    exit 1
  fi
  sleep 2
done
grep -q 'Convertisseur classique' /tmp/sync30-qa.xml
grep -q 'Redimensionner image' /tmp/sync30-qa.xml
! grep -q 'Nouvelle conversion' /tmp/sync30-qa.xml
capture accueil
tap_label 'Convertisseur classique'
dump_ui
grep -q 'Convertisseur universel' /tmp/sync30-qa.xml
grep -q 'Nouvelle conversion' /tmp/sync30-qa.xml
capture convertisseur
adb shell input keyevent 4
sleep 1
dump_ui
tap_label 'Redimensionner image'
dump_ui
grep -q 'Sélectionner une image' /tmp/sync30-qa.xml
grep -q 'Largeur' /tmp/sync30-qa.xml
grep -q 'Hauteur' /tmp/sync30-qa.xml
capture redimensionner
if [[ "$PKG" == com.sync30.converter ]]; then
  tap_label 'Sélectionner une image'
  dump_ui
  # DocumentsUI starts in Recent; the emulator contains just our one sample image.
  if [[ -n "${sample_id:-}" ]] && grep -q 'illustration.png' /tmp/sync30-qa.xml; then
    tap_label 'illustration.png'
    dump_ui
    grep -q '512 × 512 px' /tmp/sync30-qa.xml
    capture redimensionner-apercu
  else
    adb shell input keyevent 4
    sleep 1
    dump_ui
  fi
fi
! grep -q 'Convertisseur universel' /tmp/sync30-qa.xml
adb shell input keyevent 4
sleep 1
dump_ui
grep -q 'Convertisseur classique' /tmp/sync30-qa.xml
echo 'PASS UI two-tool home, classic navigation, resize navigation, return' > qa-ui.txt
adb logcat -c
if [[ "$PKG" == com.sync30.converter ]]; then
  tap_label 'Convertisseur classique'
  dump_ui
  tap_label 'Réglages'
  dump_ui
  tap_label 'Licences des composants'
  dump_ui
  grep -q 'Licences / Licenses' /tmp/sync30-qa.xml
  tap_label 'OK'
  dump_ui
  tap_label 'Diagnostic des conversions'
else
  adb shell am force-stop "$PKG"
  adb shell am start -W -n "$PKG/com.sync30.converter.MainActivity" --ez sync30_selftest true
fi
for i in $(seq 1 180); do
  adb logcat -d -s Sync30QA:I AndroidRuntime:E > qa-logcat.txt
  if grep -q 'FINAL PASS=' qa-logcat.txt; then break; fi
  if grep -q 'FATAL EXCEPTION' qa-logcat.txt; then cat qa-logcat.txt; exit 1; fi
  sleep 2
done
cat qa-logcat.txt
grep -E 'PASS |FAIL |FINAL ' qa-logcat.txt > qa-results.txt || true
grep -qE 'FINAL PASS=72 FAIL=0([^0-9]|$)' qa-logcat.txt
cat qa-ui.txt >> qa-results.txt
if [[ "$PKG" == com.sync30.converter ]]; then
  adb shell am force-stop "$PKG"
  adb shell am start -W -n "$PKG/com.sync30.converter.MainActivity"
  sleep 1
  dump_ui
  tap_label 'Convertisseur classique'
  dump_ui
  tap_label 'English'
  dump_ui
  grep -q 'Universal converter' /tmp/sync30-qa.xml
  capture en-converter
  adb shell input keyevent 4
  sleep 1
  dump_ui
  grep -q 'Classic converter' /tmp/sync30-qa.xml
  capture en-home
  tap_label 'Resize image'
  dump_ui
  grep -q 'Select an image' /tmp/sync30-qa.xml
  capture en-resize
  tap_label 'Select an image'
  dump_ui
  if [[ -n "${sample_id:-}" ]] && grep -q 'illustration.png' /tmp/sync30-qa.xml; then
    tap_label 'illustration.png'
    dump_ui
    grep -q '512 × 512 px' /tmp/sync30-qa.xml
    capture en-resize-preview
  fi
fi
