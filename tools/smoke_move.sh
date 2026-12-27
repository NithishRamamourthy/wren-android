#!/usr/bin/env bash
# Moving from an earlier Wren, in the Android emulator: smoke_move.sh <earlier apk> <new apk> <folder for the pictures>.
# The earlier Wren gets a chat and settings and makes a backup. Then the new one has to open them twice: from that backup,
# as after an uninstall, and from the earlier one's own files, as after an update.
set -uo pipefail
old=$1 new=$2 out=$3 pkg=dev.nithish.wren
data=/data/data/$pkg
cd "$(dirname "$0")/.."
mkdir -p "$out"
T=$(mktemp -d); trap 'rm -rf "$T"' EXIT
failed=0
ok() { echo "ok   $1"; }
bad() { echo "FAIL $1"; failed=1; }
ui() { python3 tools/ui.py "$@"; }
sees() { local r; if r=$(ui see "$2" "${3:-20}"); then ok "$1"; else bad "$1: $r"; fi; }
tap() { local r; r=$(ui tap "$1" "${2:-20}") || bad "tap $1: $r"; }
shot() { adb exec-out screencap -p > "$out/$1.png"; }
start() { adb shell am start -W -n $pkg/."$1" "${@:2}" 2>&1 | grep -E "Error|Exception"; sleep 2; }
version() { adb shell dumpsys package $pkg | sed -n 's/.*versionName=//p' | head -1 | tr -d '\r'; }
unpack() { # a tar of files/ and shared_prefs/ on the emulator, into the app that is installed now
  local own; own=$(adb shell stat -c %u $data | tr -d '\r')
  adb shell "tar -C $data -xf $1; chown -R $own:$own $data/files $data/shared_prefs; chmod -R u+rwX $data/files $data/shared_prefs; restorecon -RF $data"
  adb shell ls -lZ $data $data/files/chats $data/shared_prefs | grep -E "chats|json|xml|shared_prefs"
}
holds() { # what Wren has now: <how it came>
  local prefs; prefs=$(adb shell cat $data/shared_prefs/wren.xml)
  for want in 'name="hands_free" value="true"' 'name="accent" value="-12600950"' 'name="theme_mode">dark<'; do
    if grep -qF "$want" <<<"$prefs"; then ok "$1, the setting $want"; else bad "$1, the setting is gone: $want"; fi
  done
  start ChatActivity --es id moved
  sees "$1, the chat opens with its answer" "The ferry leaves at ten"
}

adb root >/dev/null; adb wait-for-device
adb uninstall $pkg >/dev/null 2>&1
adb logcat -b crash -c
adb install -g "$old" >/dev/null || exit 1
echo "In Wren $(version)"
start MainActivity; sleep 5; adb shell am force-stop $pkg
mkdir -p "$T/give/files/chats" "$T/give/shared_prefs"
cat > "$T/give/files/chats/moved.json" <<'J'
{"id":"moved","title":"Ferry to Manly","backend":"claude","dev":false,"pinned":true,"messages":[{"k":"USER","t":"When is the next ferry?"},{"k":"WREN","t":"The ferry leaves at ten."}]}
J
adb pull $data/shared_prefs/wren.xml "$T/wren.xml" >/dev/null 2>&1 || printf '<map>\n</map>\n' > "$T/wren.xml"
sed 's#<map */>#<map></map>#; s#</map>#<boolean name="onboarded" value="true" /><boolean name="hands_free" value="true" /><int name="accent" value="-12600950" /><string name="theme_mode">dark</string></map>#' "$T/wren.xml" > "$T/give/shared_prefs/wren.xml"
tar -C "$T/give" --owner=0 --group=0 -cf "$T/give.tar" files shared_prefs
adb push "$T/give.tar" /data/local/tmp/give.tar >/dev/null
unpack /data/local/tmp/give.tar
start ChatActivity --es id moved
sees "the earlier Wren opens the chat" "The ferry leaves at ten"
start BackupActivity
tap "Back up now"
saved=$(ui find 'Downloads/Wren/[^ ]+\w' 60) || { bad "no backup: $saved"; saved=none; }
name=$(basename "$saved"); echo "It made $name"
shot 80-backup-made
adb shell am force-stop $pkg
adb shell tar -C $data -cf /data/local/tmp/earlier.tar files shared_prefs
adb uninstall $pkg >/dev/null

adb install -g "$new" >/dev/null || exit 1
echo "In Wren $(version), from the backup"
start MainActivity; sleep 5
start BackupActivity
ui see "Restore from a backup" 5 >/dev/null || adb shell input swipe 540 1700 540 700 300
tap "Restore from a backup"; sleep 3; shot 81-pick
if ! ui tap "=$name" 5; then # (the picker opened somewhere else)
  ui tap "Show roots" 5; ui tap "=Downloads" 5; sleep 1; ui tap "=Wren" 5; sleep 1; tap "=$name"
fi
sleep 2; shot 82-sure
tap "=Restore"; sleep 12; shot 83-restored
adb shell am start -W -n $pkg/.MainActivity >/dev/null; sleep 3
holds "from the backup"
shot 84-chat
adb uninstall $pkg >/dev/null

adb install -g "$new" >/dev/null || exit 1
echo "In Wren $(version), from the earlier one's files"
unpack /data/local/tmp/earlier.tar
start MainActivity; sleep 5
holds "from its files"
shot 85-chat
if adb logcat -d -b crash | grep -A25 "Process: $pkg"; then echo "── Wren crashed"; failed=1; fi
python3 -c "import PIL" 2>/dev/null || python3 -m pip install -q --break-system-packages pillow
python3 tools/pictures_in_log.py "$out" 80-backup-made+81-pick+82-sure 83-restored+84-chat+85-chat
[ $failed = 0 ] && echo "Moving works"
exit $failed
