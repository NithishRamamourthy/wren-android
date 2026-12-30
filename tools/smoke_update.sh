#!/usr/bin/env bash
# An update as a phone gets it, in the Android emulator: smoke_update.sh <earlier apk> <new apk>. The new Wren goes over the
# earlier one, which was signed with the same key, and has to keep its chat and settings. Without an earlier one (a pull
# request's first build) there is nothing to try.
set -uo pipefail
old=$1 new=$2 pkg=dev.nithish.wren
data=/data/data/$pkg
cd "$(dirname "$0")/.."
[ -f "$old" ] || { echo "No earlier build to update from"; exit 0; }
failed=0
ok() { echo "ok   $1"; }
bad() { echo "FAIL $1"; failed=1; }
installed() { adb shell dumpsys package $pkg | tr -d '\r' | grep -m1 firstInstallTime; }
sum() { adb shell sha256sum "$(adb shell pm path $pkg | head -1 | tr -d '\r' | sed 's/^package://')" | cut -d' ' -f1; }
sha256sum "$old" "$new"
adb root >/dev/null; adb wait-for-device
adb uninstall $pkg >/dev/null 2>&1
adb logcat -b crash -c
adb install -g "$old" || exit 1
adb shell am start -W -n $pkg/.MainActivity >/dev/null; sleep 8; adb shell am force-stop $pkg
own=$(adb shell stat -c %u $data | tr -d '\r')
adb shell "mkdir -p $data/files/chats; echo '{\"id\":\"kept\",\"title\":\"Kept\",\"backend\":\"claude\",\"dev\":false,\"messages\":[{\"k\":\"USER\",\"t\":\"Hi\"},{\"k\":\"WREN\",\"t\":\"Still here after the update.\"}]}' > $data/files/chats/kept.json
  echo '<map><string name=\"all\">[{\"id\":1,\"text\":\"Sam is my brother\",\"at\":1}]</string></map>' > $data/shared_prefs/memory.xml
  chown -R $own:$own $data/files/chats $data/shared_prefs; restorecon -R $data"
since=$(installed)
said=$(adb install -r "$new" 2>&1 | tail -1)
[ "$said" = Success ] && ok "it installs over the earlier one" || bad "it doesn't: $said"
[ "$(sum)" = "$(sha256sum "$new" | cut -d' ' -f1)" ] && ok "and is the new one" || bad "the installed app isn't the new file"
[ "$(installed)" = "$since" ] && ok "as an update, not a new install" || bad "Android counts it as a new install"
adb shell am start -W -n $pkg/.ChatActivity --es id kept | grep -E "Error|Exception"
r=$(python3 tools/ui.py see "Still here after the update" 20) && ok "a chat is still there" || bad "the chat: $r"
adb shell am start -W -n $pkg/.MemoryActivity | grep -E "Error|Exception"
r=$(python3 tools/ui.py see "Sam is my brother" 20) && ok "and a note of its memory" || bad "the note: $r"
if adb logcat -d -b crash | grep -A25 "Process: $pkg"; then echo "── Wren crashed"; failed=1; fi
exit $failed
