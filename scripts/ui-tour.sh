#!/usr/bin/env bash
# Installs the debug APK on the emulator, clicks through the main flow and saves screenshots to shots/.
set -u
PKG=app.buildlog.maintenance
mkdir -p shots
shot() { sleep 2; adb exec-out screencap -p > "shots/$1.png"; echo "shot $1"; }
tap_text() {
  for i in 1 2 3 4 5; do
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
    xy=$(python3 - "$1" <<'PY'
import sys,re,xml.etree.ElementTree as ET
want=sys.argv[1]
for n in ET.parse('/tmp/ui.xml').iter('node'):
    if n.get('text')==want or n.get('content-desc')==want:
        a,b,c,d=map(int,re.findall(r'\d+',n.get('bounds')))
        print((a+c)//2,(b+d)//2); break
PY
)
    if [ -n "$xy" ]; then adb shell input tap $xy; echo "tap '$1' at $xy"; sleep 1.5; return 0; fi
    sleep 2
  done
  echo "NOT FOUND: $1"; return 1
}
type_text() {
  sleep 2  # let the keyboard come up before typing
  for w in $1; do adb shell input text "$w"; sleep 0.6; adb shell input keyevent KEYCODE_SPACE; sleep 0.4; done
  sleep 1.5; adb shell input keyevent KEYCODE_ESCAPE; sleep 1.5
}

adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell pm grant $PKG android.permission.POST_NOTIFICATIONS || true
adb shell am start -n $PKG/.MainActivity
sleep 8
shot 01-empty-home

tap_text "+ Property"; tap_text "Name"; type_text "Maple Court"
tap_text "Address (optional)"; type_text "120 King St W"
shot 02-add-property
tap_text "Save"
tap_text "+ Property"; tap_text "Name"; type_text "Oak Tower"; tap_text "Save"
sleep 4; shot 03-home-two-properties

tap_text "Maple Court"
tap_text "+ Task"; tap_text "What needs doing?"; type_text "Fire alarm test"
tap_text "Fire safety"; tap_text "Today"; tap_text "Monthly"
shot 04-add-task
tap_text "Save"
tap_text "+ Task"; tap_text "What needs doing?"; type_text "Boiler service"
tap_text "HVAC"; tap_text "Yearly"; tap_text "Save"
sleep 3; shot 05-property-tasks
tap_text "Done"; sleep 3; shot 06-after-done
tap_text "PDF"; shot 07-pdf-gate
tap_text "Cancel" || adb shell input keyevent KEYCODE_BACK
adb shell input keyevent KEYCODE_BACK; sleep 2
tap_text "+ Property"; shot 08-free-limit-paywall
adb shell input keyevent KEYCODE_BACK; sleep 1
tap_text "Go Pro"; shot 09-paywall
adb logcat -d | grep -E "AndroidRuntime|FATAL" | head -40 > shots/crash-log.txt || true
# Store screenshots: demo data, each screen opened directly (independent of the click-through above)
mkdir -p shots/store
for sc in home property addTask pdfGate paywall; do
  adb shell am force-stop $PKG; sleep 1
  if [ $sc = home ]; then adb shell am start -n $PKG/.MainActivity --ez demo true
  else adb shell am start -n $PKG/.MainActivity --ez demo true --es screen $sc; fi
  sleep 5; adb exec-out screencap -p > shots/store/$sc.png; echo "store shot $sc"
done
echo done
