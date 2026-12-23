#!/bin/sh
# On the emulator: installs Khata Lab, opens the app and the lab's own page, and fails on a crash. tryout.sh APK
set -e
P=com.innovation313.roshankhata.lab
adb root || true
adb wait-for-device
adb install -r "$1"
adb logcat -c
adb shell monkey -p $P -c android.intent.category.LAUNCHER 1
sleep 25
adb shell am start -n $P/com.innovation313.roshankhata.lab.LabActivity
sleep 10
adb shell pidof $P || { echo "::error::Khata Lab is not running"; adb logcat -d -s AndroidRuntime:E DEBUG:F libc:F | tail -60; exit 1; }
if adb logcat -d -s AndroidRuntime:E | grep -A12 "FATAL EXCEPTION"; then echo "::error::Khata Lab crashed"; exit 1; fi
