#!/usr/bin/env bash
# Wren's watch app in a Wear OS emulator: smoke_watch.sh <release apk> <debug apk> <folder for the pictures and the log>.
# The release, as it would be on a new watch: it asks for the phone, and for the permission. Then the build for testing,
# which has a made-up phone inside that speaks the real protocol: every screen, a spoken message, and questions.
# The emulator has no sound and no phone here: tools/pair_test.sh connects it with one.
set -uo pipefail
release=$1 debug=$2 out=$3 pkg=dev.nithish.wren.watch
cd "$(dirname "$0")/.."
mkdir -p "$out"
failed=0
ok() { echo "ok   $1"; }
bad() { echo "FAIL $1"; failed=1; }
ui() { python3 tools/ui.py "$@"; }
sees() { local r; if r=$(ui see "$2" "${3:-20}"); then ok "$1"; else bad "$1: $r"; fi; }
tap() { local r; r=$(ui tap "$1" "${2:-20}") || bad "tap $1: $r"; }
shot() { adb exec-out screencap -p > "$out/$1.png"; }
open() { adb shell am start -W --activity-clear-task -n "$pkg/dev.nithish.wren.$1" "${@:2}" 2>&1 | grep -E "Error|Exception"; sleep 2; }

adb root >/dev/null; adb wait-for-device; sleep 2
adb logcat -c; adb logcat -b crash -c
adb shell svc power stayon true
adb shell settings put global animator_duration_scale 0 # (tools/ui.py can't read a ring that turns)
adb shell wm size; adb shell wm density; adb shell getprop ro.build.version.release

echo "The release, on a new watch"
adb install "$release" || exit 1
adb shell input keyevent WAKEUP
open WearHome
for _ in 1 2 3 4 5 6; do # (the watch face comes up late after a start, over what is open)
  ui see "Connect your phone" 4 >/dev/null && break
  adb shell input keyevent WAKEUP; open WearHome
done
sees "it asks for the phone" "Connect your phone"
shot w01-new
open WearPair
sees "the first try asks for Nearby devices" "nearby" 15
shot w02-permission
ui tap "=Allow" 5 || ui tap "allow" 5
sleep 4; shot w03-no-phone
sees "with no phone paired it says so" "No phone found" 15
adb uninstall $pkg >/dev/null

echo "The build for testing, with its sample phone"
adb install -g "$debug" || exit 1
echo "Animations: $(adb shell settings get global animator_duration_scale)"
adb shell settings put global animator_duration_scale 0
open WearPair
code=$(ui find '^\d{3}\D?\d{3}$' 30) && ok "adding a phone shows a code: $code" || bad "no code: $code"
shot w03b-code
tap "=Same code"
sleep 5; open WearHome
sees "Wren's face is the button to talk" "Tap to talk"
shot w04-home
open WearChats
sees "the chats of the phone" "Train to Berlin"
shot w05-chats
open WearChat --es chat 1
sees "a chat at work, with its step" "Comparing trains"
shot w06-working
open WearChat --es chat 4
sees "a finished chat" "412 photos"
shot w07-answer
n=8
for page in 1 2 3 4 5 6 7 8 9 10 12 13 14; do # (the kinds of WearList; 11 is one routine)
  open WearList --ei page $page --es chat 3
  shot "w$(printf %02d $n)-list-$page"; n=$((n + 1))
  [ -n "$(adb shell pidof $pkg)" ] || { bad "page $page stops the app"; break; }
done
open WearHome
tap "Tap to talk"; sleep 2; shot w30-listening
sees "it listens" "Listening" 10
tap "=Done" 5; sleep 1; shot w31-heard
sleep 6; shot w32-sent; ui texts
echo "A question"
open WearHome # (the settings over it: the question comes up while the app is in front)
adb shell am start -W -n $pkg/dev.nithish.wren.WearList --ei page 14 >/dev/null; sleep 2
for _ in 1 2 3 4 5 6; do ui see "Ask to approve" 1 >/dev/null && break; adb shell input swipe 227 340 227 120 300; done
tap "Ask to approve"
sees "it shows what is asked" "Send this to Sami" 15
shot w33-question
tap "=Approve" 5; sleep 1; shot w34-approved

adb logcat -d > "$out/logcat-watch.txt"
if adb logcat -d -b crash | grep -A25 "Process: $pkg" > "$out/crashes-watch.txt"; then echo "── Wren crashed"; head -80 "$out/crashes-watch.txt"; failed=1; fi
grep -E "$pkg|AndroidRuntime" "$out/logcat-watch.txt" | grep -E " [EF] " | head -20 | cut -c1-240
python3 -c "import PIL" 2>/dev/null || python3 -m pip install -q --break-system-packages pillow
python3 tools/pictures_in_log.py "$out" w01-new+w02-permission+w03-no-phone+w03b-code w04-home+w05-chats+w06-working+w07-answer \
  "$(cd "$out" && ls w*-list-*.png | head -7 | sed 's/.png//' | paste -sd+)" "$(cd "$out" && ls w*-list-*.png | tail -n +8 | sed 's/.png//' | paste -sd+)" \
  w30-listening+w31-heard+w32-sent+w33-question+w34-approved
adb uninstall $pkg >/dev/null
[ $failed = 0 ] && echo "The watch app: all as expected"
exit $failed
