#!/usr/bin/env bash
# The phone app and the watch app together, in two emulators that share a virtual Bluetooth: pair_test.sh <phone apk>
# <watch apk> <watch apk for testing> <folder for the pictures and the logs>. PHONE and WATCH are the emulators' serials;
# both have to be started with -packet-streamer-endpoint default. As on real devices: the two are paired over
# Bluetooth, the watch is added in Wren on the phone, the six digits are compared, and then the watch reads the chats.
set -uo pipefail
phone_apk=$1 watch_apk=$2 debug_apk=$3 out=$4 pkg=dev.nithish.wren
cd "$(dirname "$0")/.."
mkdir -p "$out"
failed=0
ok() { echo "ok   $1"; }
bad() { echo "FAIL $1"; failed=1; }
p() { ANDROID_SERIAL=$PHONE "$@"; }
w() { ANDROID_SERIAL=$WATCH "$@"; }
ui() { python3 tools/ui.py "$@"; }
sees() { local r; if r=$("$2" python3 tools/ui.py see "$3" "${4:-20}"); then ok "$1"; else bad "$1: $r"; fi; }
shots() { p adb exec-out screencap -p > "$out/$1-phone.png"; w adb exec-out screencap -p > "$out/$1-watch.png"; }
finish() {
  p adb logcat -d > "$out/logcat-pair-phone.txt"; w adb logcat -d > "$out/logcat-pair-watch.txt"
  for d in p w; do $d adb logcat -d -b crash | grep -A25 "Process: $pkg" && { echo "── Wren crashed"; failed=1; }; done
  python3 -c "import PIL" 2>/dev/null || python3 -m pip install -q --break-system-packages pillow
  python3 tools/pictures_in_log.py "$out" $(cd "$out" && ls p*-phone.png | sed 's/-phone.png//' | sed 's/.*/&-phone+&-watch/')
  if [ $failed = 1 ]; then
    grep -iE "wren|WearBond|rfcomm|bond" "$out/logcat-pair-watch.txt" | tail -40 | cut -c1-200; echo ---
    grep -iE "WatchLink|WatchDesk|rfcomm|bond" "$out/logcat-pair-phone.txt" | tail -40 | cut -c1-200
  fi
  [ $failed = 0 ] && echo "Phone and watch: all as expected"
  exit $failed
}

p timeout 20 adb wait-for-device && w timeout 20 adb wait-for-device || { echo "Both emulators have to run"; exit 1; }
p adb root >/dev/null; w adb root >/dev/null; p adb wait-for-device; w adb wait-for-device; sleep 2
p adb install -g "$phone_apk" || exit 1
w adb install -g "$debug_apk" || exit 1
w adb shell input keyevent WAKEUP
for d in p w; do $d adb logcat -c; $d adb logcat -b crash -c; $d adb shell svc power stayon true; $d adb shell settings put global animator_duration_scale 0; $d adb shell svc bluetooth enable; done
sleep 5
address() { # of the phone or the watch
  { "$1" adb shell settings get secure bluetooth_address; "$1" adb shell cat /data/misc/bluedroid/bt_config.conf /data/misc/bluetooth/bt_config.conf 2>/dev/null; } \
    | tr -d '\r' | grep -oiE '([0-9a-f]{2}:){5}[0-9a-f]{2}' | head -1 | tr a-f A-F
}
at=$(address p)
echo "The phone's Bluetooth: $at, the watch's: $(address w)"

bonded() { # what the phone's Bluetooth said last about it, given some seconds
  for _ in 1 2 3 4 5 6 7 8; do
    p adb logcat -d -s BluetoothBondStateMachine | grep "Bond State Change Intent" | tail -1 | grep -q "=> BOND_BONDED" && return 0
    sleep 1
  done
  return 1
}
echo "Bluetooth pairing, by the two systems"
p ui tap "=Wait" 1 >/dev/null
p adb shell am start -W -a android.settings.BLUETOOTH_SETTINGS >/dev/null # (visible while that page is open)
p ui see "Bluetooth" 60 >/dev/null || echo "  the phone is slow"
w adb shell am start -W -n $pkg.watch/$pkg.WearBond --es phone "$at" | grep -E "Error|Exception"
sleep 6; shots p1-bonding
for _ in 1 2 3 4 5; do
  echo "  phone: $(p ui texts | cut -c1-300)"; echo "  watch: $(w ui texts | cut -c1-300)"
  w ui tap "=Pair" 3 || w ui tap "=OK" 1 || w ui tap "=Yes" 1 || w ui tap "Confirm" 1; p ui tap "=Pair" 8
  bonded && break
  w adb shell am start -W -n $pkg.watch/$pkg.WearBond --es phone "$at" >/dev/null; sleep 4
done
if bonded; then ok "the two emulators are paired"; else bad "the two emulators aren't paired"; fi
w adb logcat -d -s WearBond | tail -3
w adb uninstall $pkg.watch >/dev/null; w adb install -g "$watch_apk" || exit 1

echo "A chat on the phone, made up"
data=/data/data/$pkg
p adb shell am start -W -n $pkg/.MainActivity | grep -E "Error|Exception"; sleep 6; p adb shell am force-stop $pkg
own=$(p adb shell stat -c %u $data | tr -d '\r')
cat > "$out/pair.json" <<'J'
{"id":"pair","title":"Weekend plans","backend":"claude","dev":false,"messages":[{"k":"USER","t":"Any ideas for Sunday?"},{"k":"WREN","t":"A walk by the harbour."}]}
J
p adb shell mkdir -p $data/files/chats; p adb push "$out/pair.json" $data/files/chats/pair.json >/dev/null
p adb pull $data/shared_prefs/wren.xml "$out/wren.xml" >/dev/null 2>&1 || printf '<map>\n</map>\n' > "$out/wren.xml"
sed -i 's#<map */>#<map></map>#; s#</map>#<boolean name="onboarded" value="true" /></map>#' "$out/wren.xml"
p adb push "$out/wren.xml" $data/shared_prefs/wren.xml >/dev/null
p adb shell "chown -R $own:$own $data/files $data/shared_prefs; restorecon -R $data"

echo "Adding the watch"
p adb shell am start -W -n $pkg/.OtherDevicesActivity | grep -E "Error|Exception"
for _ in 1 2 3 4 5 6; do p ui see "=Add a watch" 1 >/dev/null && break; p adb shell input swipe 540 1700 540 700 300; done
p ui tap "=Add a watch" 5 || bad "no button to add a watch"
sees "the phone waits for a watch" p "pick this phone"
w adb shell am start -W -n $pkg.watch/$pkg.WearPair | grep -E "Error|Exception"
code=$(w ui find '^\d{3}\D?\d{3}$' 60) || { bad "the watch shows no code: $code"; code=; }
shown=$(p ui find '\b\d{3}\D?\d{3}\b' 30) || { bad "the phone shows no code: $shown"; shown=; }
shots p2-code
if [ -n "$code" ] && [ "${code//[^0-9]/}" = "${shown//[^0-9]/}" ]; then ok "both show the same six digits"; else bad "the watch shows $code, the phone $shown"; fi
[ $failed = 1 ] && finish
p ui tap "=Approve" 10; w ui tap "=Same code" 10; sleep 4; shots p3-added
sees "the phone has the watch" p "Last seen"
w adb shell am start -W -n $pkg.watch/$pkg.WearHome | grep -E "Error|Exception"
sees "the watch is connected" w "Tap to talk" 30
w adb shell am start -W -n $pkg.watch/$pkg.WearChats | grep -E "Error|Exception"
sees "it lists the phone's chat" w "Weekend plans" 30
shots p4-chats
w ui tap "Weekend plans" 5; sees "and shows its answer" w "harbour" 20
shots p5-chat

echo "Out of reach and back"
p adb shell svc bluetooth disable; sleep 4
w adb shell am force-stop $pkg.watch; w adb shell am start -W -n $pkg.watch/$pkg.WearHome | grep -E "Error|Exception"
sees "without the phone the watch says so" w "out of reach" 60
shots p6-far
p adb shell svc bluetooth enable; sleep 6
w ui tap "Try again" 10; sees "and connects again by itself afterwards, with no new code" w "Tap to talk" 60
shots p7-back
finish
