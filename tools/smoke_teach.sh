#!/usr/bin/env bash
# Wren's memory page, and a routine taught by doing it (Teach), in the Android emulator after tools/smoke_test.sh has
# installed Wren and turned on phone control: smoke_teach.sh <folder for the pictures and the log>.
# The taps come from adb, which go through Wren's recording window as a finger's do. While it records, the screen isn't
# read with uiautomator: that takes every accessibility service away, and Wren would stop recording.
set -uo pipefail
out=$1 pkg=dev.nithish.wren settings=com.android.settings
cd "$(dirname "$0")/.."
mkdir -p "$out"
data=/data/data/$pkg
T=$(mktemp -d); trap 'rm -rf "$T"' EXIT
failed=0
ok() { echo "ok   $1"; }
bad() { echo "FAIL $1"; failed=1; }
sees() { local r; if r=$(python3 tools/ui.py see "$2" "${3:-20}"); then ok "$1"; else bad "$1: $r"; fi; }
tap() { local r; r=$(python3 tools/ui.py tap "$1" "${2:-20}") || bad "tap $1: $r"; }
at() { python3 -c 'import sys; sys.path.insert(0, "tools"); import ui
print(next(("%d %d" % p for t, p in ui.nodes() if t.lower() == sys.argv[1].lower()), "0 0"))' "$1"; }
shot() { adb exec-out screencap -p > "$out/$1.png"; }
prefs() { adb shell cat $data/shared_prefs/$1.xml 2>/dev/null; }
service() { for _ in $(seq 20); do adb shell dumpsys accessibility | grep -q "Bound services:.*Wren" && break; sleep 1; done; sleep 2; }
bar() { adb shell dumpsys window windows | tr -d '\r' | awk '/Window #/ {w = /Wren recording/} w && / frame=/ {print; exit}' | grep -oE 'frame=\[[0-9,]+\]\[[0-9,]+\]' | tr -c '0-9\n' ' '; }

adb root >/dev/null; adb wait-for-device
adb logcat -b crash -c
for s in window_animation_scale transition_animation_scale animator_duration_scale; do adb shell settings put global $s 0; done
adb shell settings put secure enabled_accessibility_services $pkg/$pkg.WrenService; adb shell settings put secure accessibility_enabled 1

echo "Memory"
adb shell am start -W -n $pkg/.MemoryActivity | grep -E "Error|Exception"
sees "the page says what it is" "Short notes about you"
tap "=Add a note"; sleep 2; adb shell input text "My%spassword%sis%sswordfish"; tap "=Save"; sleep 1
prefs memory | grep -q swordfish && bad "a password was kept" || ok "a password isn't kept"
adb shell input keycombination 113 29; adb shell input text "Sam%sis%smy%sbrother"; tap "=Save"
sees "a note is in the list" "Sam is my brother"
prefs memory | grep -q "Sam is my brother" && ok "and kept" || bad "it isn't kept"
shot 100-memory

echo "Where things are in Settings, before the recording"
adb shell am force-stop $settings; adb shell am start -W -n $settings/.Settings >/dev/null; sleep 3
row=$(at "Connected devices"); echo "     Connected devices at $row"
size=$(adb shell wm size | grep -oE '[0-9]+x[0-9]+' | tail -1); w=${size%x*} h=${size#*x}
adb shell am force-stop $settings

echo "Teaching"
adb shell am start -W -n $pkg/.RoutinesActivity | grep -E "Error|Exception"
tap "=Teach a routine"; sleep 2
start=$(at Start); shot 101-teach-start
service
adb shell input tap $start; sleep 3
[ -n "$(bar)" ] && ok "the bar shows that it records" || bad "no bar"
adb shell am start -n $settings/.Settings >/dev/null; sleep 5
shot 102-teach-recording
adb shell input tap $row; sleep 5; shot 103-teach-tapped
top() { adb shell dumpsys activity activities | grep -m1 -oE "ResumedActivity.*" | tr -d '\r'; }
echo "     after the tap: $(top)"
adb shell input swipe $((w / 2)) $((h * 3 / 4)) $((w / 2)) $((h / 3)) 300; sleep 4
adb shell input keyevent BACK; sleep 3
adb shell am start -n com.android.contacts/.activities.ContactEditorActivity >/dev/null 2>&1 ||
  adb shell am start -a android.intent.action.INSERT -t vnd.android.cursor.dir/contact >/dev/null
sleep 5; adb shell input text "zebrafish"; sleep 2; shot 104-teach-typed
echo "     typing in: $(top)"
read -r _ t r b <<<"$(bar)"
adb shell input tap $((r - 110)) $(((t + b) / 2)); sleep 4
[ -z "$(bar)" ] && ok "Stop ends it" || bad "it still records"
shot 105-teach-check
sees "the steps wait to be checked" "Check your routine"
echo "     $(python3 tools/ui.py texts | cut -c1-900)"
sees "the app that was opened" "Open Settings"
sees "the row that was tapped, by its text" "Tap “Connected devices"
sees "typing is a blank" "Type {"
python3 tools/ui.py texts | grep -q zebrafish && bad "what was typed shows" || ok "and not what was typed"
adb shell dumpsys accessibility | grep -A3 -m1 "Bound services" | cut -c1-300

echo "Trimming, saving, running"
# (what came after the tap goes: the run below is about that)
for _ in 1 2 3 4 5 6; do
  last=$(python3 tools/ui.py find '^[3-9]\. .*' 4) || break
  tap "=$last"; tap "=Remove step"; sleep 1
done
tap "Name, like"; adb shell input text "Smoke"; tap "=Save"; sleep 2
prefs routines | grep -q "Smoke" && ok "it is saved" || bad "it isn't saved"
adb shell "grep -rl zebrafish $data/shared_prefs $data/files" | grep -q . && bad "what was typed was kept somewhere" || ok "what was typed is nowhere in Wren's files"
adb shell am force-stop $settings
sees "it is in the list" "=Smoke"
shot 106-teach-saved
run=$(at Run); service; adb shell input tap $run; sleep 15; shot 107-teach-ran
said() { adb shell dumpsys notification --noredact | grep -oE "“Smoke” (is done|stopped)" | head -1; }
for _ in $(seq 20); do [ -n "$(said)" ] && break; sleep 1; done
[ "$(said)" = "“Smoke” is done" ] && ok "it runs to its end" || { bad "the run: $(said)"; adb shell dumpsys notification --noredact | grep -A3 "“Smoke”" | head; }
echo "     after the run: $(top)"

adb logcat -d > "$out/logcat-teach.txt"
python3 -c "import PIL" 2>/dev/null || python3 -m pip install -q --break-system-packages pillow
python3 tools/pictures_in_log.py "$out" 100-memory+101-teach-start+102-teach-recording+103-teach-tapped 104-teach-typed+105-teach-check+106-teach-saved+107-teach-ran
if adb logcat -d -b crash | grep -A25 "Process: $pkg"; then echo "── Wren crashed"; exit 1; fi
[ $failed = 1 ] && grep -E " Wren |AndroidRuntime" "$out/logcat-teach.txt" | tail -30 | cut -c1-220
exit $failed
