#!/usr/bin/env bash
# Wren's memory (its page, and a made-up agent that asks to remember something, as in tools/smoke_instant.sh), and a routine taught by doing it (Teach), in the Android emulator after tools/smoke_test.sh has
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
# (background mode, which the test before leaves on, would run the routine on a hidden screen, and ask about Wi-Fi debugging)
adb shell settings delete secure enabled_accessibility_services >/dev/null; adb shell am force-stop $pkg
adb shell settings put global adb_wifi_enabled 0
own=$(adb shell stat -c %u $data | tr -d '\r') run=run-$(python3 -c 'print("cd" * 24)')
prefs wren > "$T/wren.xml"; grep -q "</map>" "$T/wren.xml" || printf '<map>\n</map>\n' > "$T/wren.xml"
sed -i '/name="\(bg_paired\|bg_key\|a11y_wanted\|onboarded\)"/d; s#</map>#<boolean name="onboarded" value="true" /><boolean name="a11y_wanted" value="false" /></map>#' "$T/wren.xml"
adb push "$T/wren.xml" $data/shared_prefs/wren.xml >/dev/null
echo "<map><string name=\"$run\">mem|$(date +%s)000</string></map>" > "$T/runs.xml"; adb push "$T/runs.xml" $data/shared_prefs/runs.xml >/dev/null
adb shell mkdir -p $data/files/chats
echo '{"id":"mem","title":"Memory","backend":"claude","dev":false,"messages":[]}' > "$T/mem.json"; adb push "$T/mem.json" $data/files/chats/mem.json >/dev/null
adb shell "chown -R $own:$own $data/shared_prefs $data/files/chats; restorecon -R $data"; adb shell am force-stop $pkg

echo "Memory"
adb shell am start -W -n $pkg/.MemoryActivity | grep -E "Error|Exception"
sees "the page says what it is" "Short notes about you"
tap "=Add a note"; sleep 2; adb shell input text "My%spassword%sis%sswordfish"; tap "=Save"; sleep 1
prefs memory | grep -q swordfish && bad "a password was kept" || ok "a password isn't kept"
adb shell input keycombination 113 29; adb shell input text "Sam%sis%smy%sbrother"; tap "=Save"
sees "a note is in the list" "Sam is my brother"
prefs memory | grep -q "Sam is my brother" && ok "and kept" || bad "it isn't kept"
shot 110-memory

echo "An agent asks"
adb shell am start -W -n $pkg/.ChatActivity --es id mem | grep -E "Error|Exception"
adb forward tcp:18765 tcp:"$(sed -n 's/.* PORT = \([0-9]*\);.*/\1/p' app/src/full/java/dev/nithish/wren/Edition.java | head -1)" >/dev/null
ask() { curl -s -m 60 -H "Authorization: Bearer $run" -H 'Content-Type: application/json' --data "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"tools/call\",\"params\":{\"name\":\"memory\",\"arguments\":$1}}" http://127.0.0.1:18765/mcp; }
ask '{"save":"Kim lives in Perth"}' > "$T/yes" & asked=$!
sees "a card shows the words" "Kim lives in Perth"; shot 111-memory-card
prefs memory | grep -q Perth && bad "it was kept before the OK" || ok "nothing is kept before the OK"
tap "=Approve"; wait $asked; sleep 1 # (Android writes it a moment later)
prefs memory | grep -q "Kim lives in Perth" && ok "approved, it is kept" || bad "not kept: $(head -c 300 "$T/yes")"
ask '{"save":"Kim lives in Darwin"}' > "$T/no" & asked=$!
sees "another card" "Kim lives in Darwin"; tap "=Deny"; wait $asked; sleep 1
prefs memory | grep -q Darwin && bad "denied, it was kept" || ok "denied, it isn't"
ask '{"list":true}' | grep -q "Sam is my brother" && ok "the agent can read the notes" || bad "it can't read the notes"

echo "Where things are in Settings, before the recording"
adb shell am force-stop $settings; adb shell am start -W -n $settings/.Settings >/dev/null; sleep 3
row=$(at "Connected devices") search=$(at "Search settings"); echo "     Connected devices at $row, Search settings at $search"
size=$(adb shell wm size | grep -oE '[0-9]+x[0-9]+' | tail -1); w=${size%x*} h=${size#*x}
adb shell am force-stop $settings

adb shell settings put secure enabled_accessibility_services $pkg/$pkg.WrenService; adb shell settings put secure accessibility_enabled 1
echo "Teaching"
adb shell am start -W -n $pkg/.RoutinesActivity | grep -E "Error|Exception"
tap "=Teach a routine"; sleep 2
start=$(at Start); shot 112-teach-start
service
adb shell input tap $start; sleep 3
[ -n "$(bar)" ] && ok "the bar shows that it records" || bad "no bar"
adb shell am start -n $settings/.Settings >/dev/null; sleep 5
shot 113-teach-recording
adb shell input tap $row; sleep 5; shot 114-teach-tapped
top() { adb shell dumpsys activity activities | grep -m1 -oE "ResumedActivity.*" | tr -d '\r'; }
echo "     after the tap: $(top)"
adb shell input swipe $((w / 2)) $((h * 3 / 4)) $((w / 2)) $((h / 3)) 300; sleep 4
adb shell input swipe 3 $((h / 2)) $((w / 2)) $((h / 2)) 200; sleep 4 # (Back, as a finger does it)
echo "     after Back: $(top)"
adb shell input tap $search; sleep 5; adb shell input text "zebrafish"; sleep 2; shot 115-teach-typed
echo "     typing in: $(top)"
read -r _ t r b <<<"$(bar)"
adb shell input tap $((r - 110)) $(((t + b) / 2)); sleep 4
[ -z "$(bar)" ] && ok "Stop ends it" || bad "it still records"
shot 116-teach-check
sees "the steps wait to be checked" "Check your routine"
echo "     $(python3 tools/ui.py texts | cut -c1-900)"
sees "the app that was opened" "Open Settings"
sees "the row that was tapped, by its text" "Tap “Connected devices"
sees "Back" "Press Back"
sees "typing is a blank" "Type {"
python3 tools/ui.py texts | grep -q zebrafish && bad "what was typed shows" || ok "and not what was typed"
adb shell dumpsys accessibility | grep -A3 -m1 "Bound services" | cut -c1-300

echo "Trimming, saving, running"
# (the search goes: the run below does the tap and Back)
for _ in 1 2 3 4 5 6; do
  last=$(python3 tools/ui.py find '^[4-9]\. .*' 4) || break
  tap "=$last"; tap "=Remove step"; sleep 1
done
tap "Name, like"; adb shell input text "Smoke"; tap "=Save"; sleep 2
prefs routines | grep -q "Smoke" && ok "it is saved" || bad "it isn't saved"
adb shell "grep -rl zebrafish $data/shared_prefs $data/files" | grep -q . && bad "what was typed was kept somewhere" || ok "what was typed is nowhere in Wren's files"
adb shell am force-stop $settings
sees "it is in the list" "=Smoke"
shot 117-teach-saved
run=$(at Run); service; adb shell input tap $run; sleep 15; shot 118-teach-ran
said() { adb shell dumpsys notification --noredact | grep -oE "“Smoke” (is done|stopped)" | head -1; }
for _ in $(seq 20); do [ -n "$(said)" ] && break; sleep 1; done
[ "$(said)" = "“Smoke” is done" ] && ok "it runs to its end" || { bad "the run: $(said)"; adb shell dumpsys notification --noredact | grep -A3 "“Smoke”" | head; }
echo "     after the run: $(top)"

adb logcat -d > "$out/logcat-teach.txt"
python3 -c "import PIL" 2>/dev/null || python3 -m pip install -q --break-system-packages pillow
python3 tools/pictures_in_log.py "$out" 110-memory+111-memory-card 112-teach-start+113-teach-recording+114-teach-tapped 115-teach-typed+116-teach-check+117-teach-saved+118-teach-ran
if adb logcat -d -b crash | grep -A25 "Process: $pkg"; then echo "── Wren crashed"; exit 1; fi
[ $failed = 1 ] && grep -E " Wren |AndroidRuntime" "$out/logcat-teach.txt" | tail -30 | cut -c1-220
exit $failed
