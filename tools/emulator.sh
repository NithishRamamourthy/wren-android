#!/usr/bin/env bash
# Starts an Android emulator without a window and waits until it is up: emulator.sh <name> <port> <system image> <device>
# <memory in MB>. Its serial is emulator-<port>. Emulators that run at the same time share one virtual Bluetooth.
set -euo pipefail
name=$1 port=$2 image=$3 device=$4 memory=$5
mkdir -p "$ANDROID_AVD_HOME"
"$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" emulator platform-tools "$image" </dev/null | tail -1
echo no | "$ANDROID_HOME/cmdline-tools/latest/bin/avdmanager" create avd -n "$name" -k "$image" -d "$device"
# (a runner has little room, least of all for two)
sed -i '/^disk.dataPartition.size/d' "$ANDROID_AVD_HOME/$name.avd/config.ini"
echo "disk.dataPartition.size=2G" >> "$ANDROID_AVD_HOME/$name.avd/config.ini"
df -h "$ANDROID_AVD_HOME" | tail -1
nohup "$ANDROID_HOME/emulator/emulator" -avd "$name" -port "$port" -no-window -no-audio -no-boot-anim -no-snapshot \
  -gpu swiftshader_indirect -memory "$memory" -packet-streamer-endpoint default > "emulator-$name.log" 2>&1 &
sleep 10; kill -0 $! || { cat "emulator-$name.log"; exit 1; }
timeout 420 "$ANDROID_HOME/platform-tools/adb" -s "emulator-$port" wait-for-device shell \
  'while [ "$(getprop sys.boot_completed)" != 1 ]; do sleep 2; done; sleep 8' || { tail -20 "emulator-$name.log"; exit 1; }
# (a slow runner makes the system's own apps late, and Android would put a question about that over everything)
"$ANDROID_HOME/platform-tools/adb" -s "emulator-$port" shell settings put global hide_error_dialogs 1
