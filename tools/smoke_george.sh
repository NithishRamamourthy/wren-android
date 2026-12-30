#!/usr/bin/env bash
# George in the Android emulator, after tools/smoke_voice.sh: smoke_george.sh <folder for the pictures and the log>. His
# files come from where Wren gets them, checked as Wren checks them; the page shows him before and after, "Hear George"
# has to end in sound played by Wren, Stop has to end it, and Remove has to leave the phone's voice.
# As there, the helper and sherpa-onnx's libraries are x86_64 programs from the same source: ONNX Runtime crashes under
# the emulator's translation. So this says nothing about how fast he is on a phone.
set -uo pipefail
out=$1 pkg=dev.nithish.wren
cd "$(dirname "$0")/.."
mkdir -p "$out"
J=app/src/main/java/dev/nithish/wren data=/data/data/$pkg
T=$(mktemp -d); trap 'rm -rf "$T"' EXIT
failed=0
ok() { echo "ok   $1"; }
bad() { echo "FAIL $1"; failed=1; }
sees() { local r; if r=$(python3 tools/ui.py see "$2" "${3:-20}"); then ok "$1"; else bad "$1: $r"; fi; }
tap() { local r; r=$(python3 tools/ui.py tap "$1" "${2:-20}") || bad "tap $1: $r"; }
shot() { adb exec-out screencap -p > "$out/$1.png"; }
down() { adb shell input swipe 540 1700 540 900 400; sleep 1; }
helpers() { adb shell ps -A -o ARGS 2>/dev/null | grep -c "[l]ibwrentts.so"; }
sounds() { adb shell dumpsys audio | grep "AudioPlaybackConfiguration" | grep "state:started" | grep -c "USAGE_ASSISTANT"; }
until_() { local n; for n in $(seq "$3"); do [ "$($1)" = "$2" ] && { echo "$n"; return 0; }; sleep 1; done; return 1; }

adb root >/dev/null; adb wait-for-device
adb logcat -b crash -c
export ONPHONE_DIR=$T/op
url=$(sed -n 's/.*URL = "\(https[^"]*\)".*/\1/p' $J/George.java)
while IFS='|' read -r name sum; do
  said=$(bash linux/onphone-get george "$url$name" "$sum" "$name" 2>&1 | tail -1)
  if [ "$said" = OK ]; then ok "downloaded and checked: $name"; else bad "$name: $said"; fi
done < <(sed -n 's/^ *{"\([a-z.-]*\)", "[0-9]*", "\([0-9a-f]\{64\}\)"}.*/\1|\2/p' $J/George.java)
ndk=$(ls -d "$ANDROID_HOME"/ndk/27.* | sort -V | tail -1)
"$ndk"/toolchains/llvm/prebuilt/linux-x86_64/bin/x86_64-linux-android30-clang -O2 -Ithird_party/sherpa-onnx -o "$T/tts-x86" native/tts.c -ldl || exit 1

adb shell am force-stop $pkg
adb pull $data/shared_prefs/wren.xml "$T/wren.xml" >/dev/null
sed -i '/name="wake_word"/d; /name="speech_engine"/d; s#</map>#<string name="speech_engine">george</string></map>#' "$T/wren.xml"
own=$(adb shell stat -c %u $data | tr -d '\r')
adb push "$T/wren.xml" $data/shared_prefs/wren.xml >/dev/null
fix() { adb shell "chown -R $own:$own $data/no_backup $data/shared_prefs; restorecon -R $data"; }
fix; adb shell am force-stop $pkg
adb shell am start -W -n $pkg/.SetupActivity --es page voice | grep -E "Error|Exception"
sleep 2; down
sees "before the download, the page says who reads" "voice reads your replies"
shot 96-george-download

adb shell am force-stop $pkg
adb shell mkdir -p $data/no_backup/george
adb push "$T/op/george/." $data/no_backup/george/ >/dev/null
adb push "$T/tts-x86" /data/local/tmp/tts-x86 >/dev/null
lib=$(adb shell pm path $pkg | head -1 | tr -d '\r' | sed 's/^package://; s#/base.apk$#/lib/arm64#')
adb shell "cat /data/local/tmp/tts-x86 > $lib/libwrentts.so"
fix; adb shell am force-stop $pkg
adb shell am start -W -n $pkg/.SetupActivity --es page voice | grep -E "Error|Exception"
sleep 2; down
shot 97-george
tap "Hear George"
if n=$(until_ sounds 1 90); then ok "he is heard, after about $n s here"; else bad "no sound was played"; fi
[ "$(helpers)" = 1 ] && ok "from his own helper" || bad "his helper doesn't run"
if until_ sounds 0 40 >/dev/null; then ok "and ends"; else bad "he goes on"; fi
tap "Hear George"
if n=$(until_ sounds 1 40); then ok "again, with the voice loaded: about $n s"; else bad "no sound the second time"; fi
until_ sounds 0 40 >/dev/null
echo "What the helper said: $(adb shell cat $data/cache/george.log 2>/dev/null | tail -3)"
adb logcat -d | grep -i "george" | grep -v ImeTracker | tail -5 | cut -c1-220
tap "=Remove"; sleep 1; tap "=Remove"
sleep 4
[ "$(helpers)" = 0 ] && ok "removed: his helper is gone" || bad "his helper still runs"
adb shell ls $data/no_backup | grep -q george && bad "his files are still there" || ok "and his files"
adb shell ls $data/no_backup/parakeet/lib | grep -q libonnxruntime && ok "the libraries stay for \"Hey Wren\"" || bad "the libraries are gone, though \"Hey Wren\" needs them"
adb shell cat $data/shared_prefs/wren.xml | grep -q 'speech_engine">phone<' && ok "and the phone's voice is chosen" || bad "the voice is still George"
shot 98-george-removed
python3 tools/pictures_in_log.py "$out" 96-george-download+97-george+98-george-removed
if adb logcat -d -b crash | grep -A25 "Process: $pkg"; then echo "── Wren crashed"; exit 1; fi
exit $failed
