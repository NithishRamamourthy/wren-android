#!/usr/bin/env bash
# Hands-free chat and "Hey Wren" in the Android emulator, after tools/smoke_test.sh has installed Wren and turned on the
# accessibility service: smoke_voice.sh <folder for the pictures and the log>. Switched off, Wren must not have used the
# microphone; switched on, the keyword helper must run on Android, hear words in the model's own recordings, and rest
# with the screen off. The emulator has no sound, so nobody says "Hey Wren" here: that takes a phone.
# The emulator's own processor is x86_64, and ONNX Runtime crashes under its translation of arm64 programs. So the
# helper and its libraries are put in as x86_64 programs, built from the same source: everything else is as on a phone.
set -uo pipefail
out=$1 pkg=dev.nithish.wren
cd "$(dirname "$0")/.."
mkdir -p "$out"
J=app/src/main/java/dev/nithish/wren
T=$(mktemp -d); trap 'rm -rf "$T"' EXIT
failed=0
check() { if [ "$2" = "$3" ]; then echo "ok   $1"; else echo "FAIL $1: wanted $2, got $3"; failed=1; fi; }
shot() { adb exec-out screencap -p > "$out/$1.png"; }
helpers() { adb shell ps -A -o ARGS 2>/dev/null | grep -c "[l]ibwrenwake.so"; }
until_helpers() { for _ in $(seq 30); do [ "$(helpers)" = "$1" ] && break; sleep 1; done; helpers; }
recorded() { adb shell dumpsys audio | grep -c "rec .*$pkg"; }
text() { sed -n "s/.*$2 = \"\([^\"]*\)\";.*/\1/p" "$J/$1.java" | head -1; }
# (not uiautomator to read the screen: it takes every accessibility service away while it looks)
control() { # on|off
  if [ "$1" = on ]; then adb shell settings put secure enabled_accessibility_services $pkg/$pkg.WrenService; adb shell settings put secure accessibility_enabled 1
  else adb shell settings delete secure enabled_accessibility_services >/dev/null; fi
}

adb root >/dev/null; adb wait-for-device
adb logcat -c; adb logcat -b crash -c
check "switched off, no microphone was used" 0 "$(recorded)"
check "and no helper runs" 0 "$(helpers)"

echo "Fetching sherpa-onnx's libraries and the keyword model, as Wren does"
V=$(text Parakeet SHERPA) base=https://github.com/k2-fsa/sherpa-onnx/releases/download
model=$base/kws-models/sherpa-onnx-kws-zipformer-gigaspeech-3.3M-2024-01-01.tar.bz2
export ONPHONE_DIR=$T/op
curl -sSfL -o "$T/libs.tar.bz2" "$base/v$V/sherpa-onnx-v$V-android.tar.bz2"
check "libraries" OK "$(bash linux/onphone-get stt-lib "file://$T/libs.tar.bz2" "$(text Parakeet LIB_SHA)" "$V" 2>&1 | tail -1)"
check "model" OK "$(bash linux/onphone-get wake-model "$model" "$(text WakeWord MODEL_SHA)" 2>&1 | tail -1)"
mkdir "$T/x"; curl -sSfL "$model" | tar xj -C "$T/x" --strip-components=1
python3 -I - "$T/x/test_wavs/1.wav" "$T/words.raw" <<'P'
import sys, wave
w = wave.open(sys.argv[1]); open(sys.argv[2], "wb").write(w.readframes(w.getnframes()) + b"\0" * 32000)
P

mkdir "$T/x86"; tar xjf "$T/libs.tar.bz2" -C "$T/x86" --strip-components=3 ./jniLibs/x86_64/libsherpa-onnx-c-api.so ./jniLibs/x86_64/libonnxruntime.so
ndk=$(ls -d "$ANDROID_HOME"/ndk/27.* | sort -V | tail -1)
"$ndk"/toolchains/llvm/prebuilt/linux-x86_64/bin/x86_64-linux-android30-clang -O2 -Ithird_party/sherpa-onnx -o "$T/wake-x86" native/wake.c -ldl -lm || exit 1

adb shell am force-stop $pkg
data=/data/data/$pkg
own=$(adb shell stat -c %u $data | tr -d '\r')
adb shell mkdir -p $data/no_backup/parakeet $data/no_backup/wake $data/shared_prefs $data/files/chats
adb push "$T/op/stt/lib" $data/no_backup/parakeet/ >/dev/null; adb push "$T/op/wake/model/." $data/no_backup/wake/ >/dev/null
adb push "$T/words.raw" "$T/x/test_wavs/test_keywords.txt" /data/local/tmp/ >/dev/null
adb pull $data/shared_prefs/wren.xml "$T/wren.xml" >/dev/null 2>&1 || printf '<map>\n</map>\n' > "$T/wren.xml"
sed -i 's#<map */>#<map></map>#; s#</map>#<boolean name="onboarded" value="true" /><boolean name="hands_free" value="true" /><boolean name="wake_word" value="true" /></map>#' "$T/wren.xml"
adb push "$T/wren.xml" $data/shared_prefs/wren.xml >/dev/null
echo '{"id":"smoke","title":"Smoke","backend":"claude","dev":false,"messages":[]}' > "$T/smoke.json"
adb push "$T/smoke.json" $data/files/chats/smoke.json >/dev/null
adb shell "chown -R $own:$own $data/no_backup $data/shared_prefs $data/files/chats; chmod -R 700 $data/no_backup; restorecon -R $data"
# (the system starts Wren again some seconds after a stop, for its Quick Settings tile: maybe before the chat was there)
[ -n "$(adb shell pidof $pkg)" ] && echo "     Wren had started by itself meanwhile"
adb shell am force-stop $pkg

echo "The helper itself, on Android"
lib=$(adb shell pm path $pkg | head -1 | tr -d '\r' | sed 's/^package://; s#/base.apk$#/lib/arm64#')
helper() { adb shell "$lib/libwrenwake.so $data/no_backup/wake $1 0.05 \"$2\" $data/no_backup/parakeet/lib < /data/local/tmp/words.raw 2>&1" | tr -d '\r' | paste -sd' '; }
echo "     as in the APK, translated: $(helper 0 A)"
adb push "$T/wake-x86" /data/local/tmp/wake-x86 >/dev/null; adb push "$T/x86/." $data/no_backup/parakeet/lib/ >/dev/null
adb shell "cat /data/local/tmp/wake-x86 > $lib/libwrenwake.so; chown -R $own:$own $data/no_backup; chmod -R 700 $data/no_backup; restorecon -R $data"
check "it hears the two words that are in a recording" "READY $V WAKE WAKE" "$(helper "$V" '$(cat /data/local/tmp/test_keywords.txt)')"
check "and no \"Hey Wren\", which isn't" "READY $V" "$(helper "$V" $'\u2581HE Y \u2581W RE N')"
check "another version of the libraries is refused" "ERROR sherpa-onnx $V is not 0" "$(helper 0 A)"

echo "Switched on"
control on
adb shell am start -W -n $pkg/.SetupActivity --es page voice | grep -E "Error|Exception"
check "Wren listens for it" 1 "$(until_helpers 1)"
sleep 2; shot 92-voice-settings
for _ in $(seq 30); do [ "$(recorded)" -gt 0 ] && break; sleep 1; done # (the model loads first)
[ "$(recorded)" -gt 0 ] && echo "ok   and has the microphone" || { echo "FAIL Android shows no microphone of Wren's"; failed=1; }
for _ in 1 2 3 4 5 6; do adb shell input swipe 540 1800 540 500 300; done; sleep 1
shot 93-hey-wren-settings
check "it goes on" 1 "$(helpers)"
echo "What the helper said: $(adb shell cat $data/cache/wake.log 2>/dev/null | tail -3)"
adb shell input keyevent SLEEP
check "with the screen off it rests" 0 "$(until_helpers 0)"
adb shell input keyevent WAKEUP; adb shell wm dismiss-keyguard
check "and is back when the phone is used" 1 "$(until_helpers 1)"

echo "Phone control off and on again, then a hands-free chat (the old bubble must not get in its way)"
control off
check "without phone control it rests" 0 "$(until_helpers 0)"
control on
check "with it, it listens again" 1 "$(until_helpers 1)"
adb shell am start -W -n $pkg/.ChatActivity --es id smoke --es listen hands | grep -E "Error|Exception"
sleep 1; shot 94-hands-free
said=$(for _ in 1 2 3; do adb shell dumpsys notification --noredact | grep -o "Hands-free chat with [A-Za-z ]*" | head -1; sleep 1; done | sort -u)
check "it starts, with its notification" "Hands-free chat with Claude Code" "$said"
sleep 5; shot 95-hands-free-later
[ -n "$said" ] || { adb shell dumpsys activity activities | grep -m3 -E "ResumedActivity|Hist"; adb logcat -d | grep -E "Start proc .*$pkg|Killing .*$pkg|Force stopping $pkg" | tail; }
adb logcat -d | grep -iE "toast|Hands-free" | grep -i "$pkg\|hands" | tail -3
adb shell input keyevent SLEEP
talks() { adb shell dumpsys notification --noredact | sed -n '/Notification List/,/^  *$/p' | grep -c 'Hands-free chat with'; }
for n in $(seq 15); do [ "$(talks)" = 0 ] && break; sleep 1; done # (Android is slow to say so in an emulator)
check "the screen off ends it" 0 "$(talks)"; echo "     after $n s"
adb shell input keyevent WAKEUP; adb shell wm dismiss-keyguard; sleep 1

adb logcat -d > "$out/logcat-voice.txt"
# the pictures, small, in the log too: for whoever can read that but not download the files
python3 -c "import PIL" 2>/dev/null || python3 -m pip install -q --break-system-packages pillow
python3 tools/pictures_in_log.py "$out" 92-voice-settings+93-hey-wren-settings+94-hands-free+95-hands-free-later
if adb logcat -d -b crash | grep -A25 "Process: $pkg" > "$out/crashes-voice.txt"; then echo "── Wren crashed"; head -80 "$out/crashes-voice.txt"; exit 1; fi
if [ $failed = 1 ]; then grep -iE "wren|AudioRecord|AudioPolicy|AudioFlinger" "$out/logcat-voice.txt" | grep -vE "ImeTracker|WindowManager|AudioFlinger: mixer" | tail -60 | cut -c1-220; adb shell dumpsys audio | grep -iA12 "recording activity" | cut -c1-220 | head -40; fi
[ $failed = 0 ] && echo "No crash, all as expected"
exit $failed
