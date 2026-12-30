#!/usr/bin/env bash
# Instant commands and the speed check in the Android emulator, after tools/smoke_test.sh has installed Wren:
# smoke_instant.sh <folder for the pictures and the log>. Each command is typed in a chat; what the phone did is asked of
# Android itself. Wi-Fi and Bluetooth go first without background mode (Android's switch opens), then through its real
# helper, started here by adb: pairing over Wireless debugging takes a phone. The speed check times a made-up agent, which
# talks to Wren's server as linux/wren-run does.
set -uo pipefail
out=$1 pkg=dev.nithish.wren
cd "$(dirname "$0")/.."
mkdir -p "$out"
data=/data/data/$pkg
T=$(mktemp -d); trap 'rm -rf "$T"' EXIT
failed=0
ok() { echo "ok   $1"; }
bad() { echo "FAIL $1"; failed=1; }
is() { if [ "$2" = "$3" ]; then ok "$1"; else bad "$1: wanted $2, got $3"; fi; }
ui() { python3 tools/ui.py "$@"; }
tap() { local r; r=$(ui tap "$1" "${2:-20}") || bad "tap $1: $r"; }
shot() { adb exec-out screencap -p > "$out/$1.png"; }
front() { adb shell dumpsys activity activities | grep -m1 -E "topResumedActivity|mResumedActivity" | tr -d '\r'; }
said() { adb shell cat $data/files/chats/inst.json | python3 -c '
import json, sys
print([m["t"] for m in json.load(sys.stdin)["messages"] if m["k"] != "STEP"][-1])' 2>/dev/null; }
count() { adb shell cat $data/files/chats/inst.json | python3 -c 'import json, sys; print(len(json.load(sys.stdin)["messages"]))' 2>/dev/null; }
say() { # types it in the chat, sends it, and prints Wren's line
  local n; n=$(count)
  adb shell "am start -W -f 0x10008000 -n $pkg/.ChatActivity --es id inst --es draft '$1'" | grep -E "Error|Exception" >&2
  ui tap "=Send" 15 >/dev/null || echo "no Send button" >&2
  for _ in $(seq 20); do [ "$(count)" -ge $((n + 2)) ] && break; sleep 0.5; done
  sleep 1; said
}

adb root >/dev/null; adb wait-for-device
adb logcat -c; adb logcat -b crash -c
adb shell settings delete secure enabled_accessibility_services >/dev/null
adb shell am force-stop $pkg
own=$(adb shell stat -c %u $data | tr -d '\r')
key=$(python3 -c 'print("5a" * 32)') run=run-$(python3 -c 'print("ab" * 24)')
adb pull $data/shared_prefs/wren.xml "$T/wren.xml" >/dev/null 2>&1 || printf '<map>\n</map>\n' > "$T/wren.xml"
prefs() { # <what to add>
  sed -i 's#<map */>#<map></map>#; /name="\(bg_paired\|bg_key\|a11y_wanted\|hands_free\|wake_word\|onboarded\|speak_replies\)"/d' "$T/wren.xml"
  sed "s#</map>#<boolean name=\"onboarded\" value=\"true\" /><boolean name=\"a11y_wanted\" value=\"false\" />$1</map>#" "$T/wren.xml" > "$T/now.xml"
  adb push "$T/now.xml" $data/shared_prefs/wren.xml >/dev/null
  adb shell "chown -R $own:$own $data/shared_prefs $data/files/chats; restorecon -R $data"
}
adb shell mkdir -p $data/files/chats
echo '{"id":"inst","title":"Instant","backend":"claude","dev":false,"messages":[]}' > "$T/inst.json"
adb push "$T/inst.json" $data/files/chats/inst.json >/dev/null
echo "<map><string name=\"$run\">inst|$(date +%s)000</string></map>" > "$T/runs.xml"
adb push "$T/runs.xml" $data/shared_prefs/runs.xml >/dev/null
prefs ""
adb shell am force-stop $pkg

echo "The clock, the volume and the torch"
r=$(say "Set a timer for 25 minutes"); is "a timer" "Timer set for 25 minutes." "$r"
echo "     in front: $(front)"; shot 100-timer
adb shell dumpsys notification --noredact | grep -iE "deskclock|clock" | grep -oE "android.title=[^,]*|pkg=[a-z.]*clock[a-z.]*" | sort -u | head -4
r=$(say "Wake me up at 6:45 am"); case $r in "Alarm set for 6:45"*AM*" "to*) ok "an alarm: $r" ;; *) bad "an alarm: $r" ;; esac
echo "     Android says: $(adb shell settings get system next_alarm_formatted) $(adb shell dumpsys alarm | grep -iA3 "next alarm clock" | grep -oE "[0-9-]+ [0-9:]+" | head -1)"
r=$(say "set the volume to 60%"); is "the volume" "Media volume 60%." "$r"
adb shell cmd media_session volume --stream 3 --get | grep -i "volume is"
r=$(say "volume down"); echo "     $r"; case $r in "Media volume "[45]*) ok "a step down" ;; *) bad "a step down: $r" ;; esac
if adb shell pm has-feature android.hardware.camera.flash | grep -q true; then
  r=$(say "torch on"); is "the torch" "Torch on." "$r"
  r=$(say "turn the torch off"); is "and off" "Torch off." "$r"
else echo "     this emulator has no torch"; fi
is "every message has its answer, and nothing went to an agent" 0 "$(adb shell cat $data/files/chats/inst.json | python3 -c '
import json, sys
print(sum(1 for m in json.load(sys.stdin)["messages"] if not m.get("in")))')"
shot 101-chat

echo "Wi-Fi and Bluetooth without background mode"
wifi() { adb shell cmd wifi status | head -1 | tr -d '\r'; }
is "Wi-Fi is on to begin with" "Wifi is enabled" "$(wifi)"
r=$(say "Turn on Wi-Fi"); is "asked for what is so already" "Wi-Fi is already on." "$r"
r=$(say "Turn off Wi-Fi"); case $r in "Android has you switch Wi-Fi yourself"*"background mode set up"*) ok "it says why" ;; *) bad "it said: $r" ;; esac
case $(front) in *Panel*|*settings*) ok "Android's switch is open: $(front | grep -oE '[a-zA-Z.]+/[a-zA-Z.]+')" ;; *) bad "in front: $(front)" ;; esac
shot 102-wifi-panel
is "and Wi-Fi is as it was" "Wifi is enabled" "$(wifi)"

echo "With its helper"
adb shell am force-stop $pkg
prefs "<boolean name=\"bg_paired\" value=\"true\" /><string name=\"bg_key\">$key</string>"
mkdir -p "$T/bin"; printf '#!/system/bin/sh\necho "Result: Bundle[{key=%s}]"\n' "$key" > "$T/bin/content" # (Wren's own part in its place)
adb push "$T/bin/content" /data/local/tmp/content >/dev/null; adb shell chmod 755 /data/local/tmp/content
apk=$(adb shell pm path $pkg | head -1 | tr -d '\r' | sed 's/^package://')
port=$(sed -n 's/.* PORT = \([0-9]*\);.*/\1/p' app/src/full/java/dev/nithish/wren/Background.java | head -1)
adb shell "su 2000 sh -c 'PATH=/data/local/tmp:\$PATH CLASSPATH=$apk setsid app_process / $pkg.Shell $port $pkg.helper 0 >/data/local/tmp/helper.log 2>&1 </dev/null &'"
sleep 5; adb shell cat /data/local/tmp/helper.log | head -5; adb shell ps -A -o USER,ARGS | grep "[S]hell $port" || echo "the helper isn't running"
r=$(say "Turn off Wi-Fi"); is "Wi-Fi off, at once" "Wi-Fi off." "$r"; is "Android agrees" "Wifi is disabled" "$(wifi)"
r=$(say "wifi on please"); is "and on" "Wi-Fi on." "$r"; is "Android agrees" "Wifi is enabled" "$(wifi)"
bt() { adb shell settings get global bluetooth_on | tr -d '\r'; }
was=$(bt); echo "     Bluetooth was $was"
[ "$was" = 1 ] || { r=$(say "Turn on Bluetooth"); is "Bluetooth on" "Bluetooth on." "$r"; }
r=$(say "Turn off Bluetooth"); is "Bluetooth off" "Bluetooth off." "$r"; is "Android agrees" 0 "$(bt)"
r=$(say "Turn on Bluetooth"); is "and on" "Bluetooth on." "$r"; is "Android agrees" 1 "$(bt)"
shot 103-switched

echo "The speed check"
# (a while after Wi-Fi is back, Android asks about wireless debugging, over whatever is open: answered, and the page again)
on=no
for go in 1 2 3; do
  adb shell am start -W -f 0x10008000 -n $pkg/.SetupActivity --es page about | grep -E "Error|Exception"
  adb shell input swipe 540 1700 540 700 300; sleep 1
  ui see "It’s on" 1 >/dev/null && { on=yes; break; }
  tap "=Speed check"
  ui see "It’s on" 10 >/dev/null && { on=yes; break; }
  echo "     try $go, in front: $(front). It says: $(ui texts | cut -c1-300)"
  ui see "wireless debugging" 1 >/dev/null && ui tap "=Allow" 3 >/dev/null
done
is "it is on" yes $on
say "volume 40%" >/dev/null
before=$(count)
r=$(say "What is the battery at?"); echo "     without an agent here, a question ends as before: $r"
adb forward tcp:18765 tcp:"$(sed -n 's/.* PORT = \([0-9]*\);.*/\1/p' app/src/full/java/dev/nithish/wren/Edition.java | head -1)" >/dev/null
post() { curl -s -m 20 -o "$T/answer" -w '%{http_code}' -H "Authorization: Bearer $run" -H 'Content-Type: application/json' --data "$2" "http://127.0.0.1:18765/$1"; }
event() { post event "$1" | grep -q 204 || bad "an event wasn't taken: $1"; }
event '{"type":"system","subtype":"init","model":"claude-haiku-test","wren_session":"inst"}'
sleep 1
post mcp '{"jsonrpc":"2.0","id":1,"method":"tools/call","params":{"name":"device_status","arguments":{}}}' >/dev/null
grep -q "Battery" "$T/answer" && ok "the made-up agent used a phone tool" || bad "the tool said: $(head -c 300 "$T/answer")"
curl -s -m 5 -o /dev/null -H "Authorization: Bearer $run" http://127.0.0.1:18765/notes
sleep 1
event '{"type":"assistant","message":{"content":[{"type":"text","text":"SECRETWORDS about the battery"}]},"wren_session":"inst"}'
event '{"type":"wren_done","wren_session":"inst"}'
sleep 1
adb shell am start -W -f 0x10008000 -n $pkg/.SetupActivity --es page about | grep -E "Error|Exception"
adb shell input swipe 540 1700 540 500 300; sleep 2; shot 104-speed-check
all=$(ui find '(?s)Wren \S+ speed check:.*' 15); echo "     $all"
for want in "2 requests" "1. instant, Wren" "2. typed, Claude Code claude-haiku-test" "Starting the agent" "First answer" "Other phone tools" "Thinking between steps" "asking for added messages"; do
  grep -qF -- "$want" <<<"$all" && ok "it has: $want" || bad "it lacks: $want"
done
for no in SECRETWORDS battery Battery "volume 40"; do grep -qF -- "$no" <<<"$all" && bad "it holds words: $no"; done
[ $failed = 0 ] && ok "and nothing that was said"

adb shell pkill -f "Shell $port"
adb logcat -d > "$out/logcat-instant.txt"
python3 tools/pictures_in_log.py "$out" 100-timer+101-chat+102-wifi-panel 103-switched+104-speed-check
if adb logcat -d -b crash | grep -A25 "Process: $pkg"; then echo "── Wren crashed"; exit 1; fi
[ $failed = 0 ] || grep -iE "instant command|WREN_SHELL|helper" "$out/logcat-instant.txt" | tail -30 | cut -c1-240
exit $failed
