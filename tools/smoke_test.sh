#!/usr/bin/env bash
# Starts Wren in the Android emulator and opens its screens one after the other: smoke_test.sh <apk> <folder for the
# pictures and the log>. Fails when Wren crashes. Needs a running emulator that runs arm64 programs (a google_apis image)
# and lets adb be root. It doesn't install an agent or use the phone: that takes an account and a real phone.
set -uo pipefail
apk=$1 out=$2 pkg=dev.nithish.wren
cd "$(dirname "$0")/.."
mkdir -p "$out"
crashes() { adb logcat -d -b crash | grep -A25 "Process: $pkg" ; }
shot() { adb exec-out screencap -p > "$out/$1.png"; }
adb root >/dev/null; adb wait-for-device; sleep 3
adb install -g "$apk" || exit 1
adb logcat -c; adb logcat -b crash -c
echo "Opening Wren"
adb shell am start -W -n $pkg/.MainActivity | grep -E "Status|Activity|Error"
sleep 8; shot 01-first-start
adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb exec-out cat /sdcard/ui.xml | grep -oE 'text="[^"]+"' | head -20
[ -n "$(adb shell pidof $pkg)" ] || { echo "Wren isn't running"; crashes; exit 1; }
echo "Turning on the accessibility service"
adb shell settings put secure enabled_accessibility_services $pkg/$pkg.WrenService
adb shell settings put secure accessibility_enabled 1
sleep 5
adb shell dumpsys accessibility | grep -m1 -E "Bound services|Enabled services"
adb shell input keyevent HOME; sleep 2; shot 02-bubble
# every screen the manifests declare
n=2
for a in $(sed -e 's/<!--.*-->//' app/src/main/AndroidManifest.xml app/src/full/AndroidManifest.xml | tr '\n' ' ' \
    | grep -oE '<activity +[^>]*android:name="\.[A-Za-z]+"' | grep -oE '\.[A-Za-z]+"$' | tr -d '"'); do
  n=$((n + 1))
  said=$(adb shell am start -W -n $pkg/$a 2>&1 | grep -E "Error|Exception" | head -1)
  sleep 1; shot "$(printf %02d $n)-${a#.}"
  bad=$(adb logcat -d -b crash | grep -c "Process: $pkg")
  echo "  $a ${said:-opened}${bad:+, crashes so far: $bad}"
done
adb shell cmd statusbar add-tile $pkg/.StartTile; adb shell cmd statusbar expand-settings; sleep 3; shot 90-quick-settings
adb shell cmd statusbar click-tile $pkg/.StartTile; sleep 3; shot 91-tile-pressed
adb logcat -d > "$out/logcat.txt"
if crashes > "$out/crashes.txt"; then echo "── Wren crashed"; cat "$out/crashes.txt" | head -80; exit 1; fi
echo "No crash"
