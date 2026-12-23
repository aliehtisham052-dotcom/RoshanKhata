#!/bin/sh
# On the emulator: installs the test APK, puts the two random models where it can read them, and runs TryOutTest. tryout.sh HANDOVER
set -e
adb install -r "$1/ModelTest.apk"
adb install -r -t "$1/ModelTest-androidTest.apk"
adb push "$1/random-qwen3.gguf" "$1/random-qwen35.gguf" /data/local/tmp/
adb shell chmod 644 /data/local/tmp/random-qwen3.gguf /data/local/tmp/random-qwen35.gguf
adb logcat -c
adb shell am instrument -w com.innovation313.modeltest.test/androidx.test.runner.AndroidJUnitRunner | tee /tmp/tryout.txt
if ! grep -q "^OK (" /tmp/tryout.txt; then
  grep -E "Error|Exception|FAIL|crashed" /tmp/tryout.txt | head -5 | sed 's/^/::error::/'
  adb logcat -d -s AndroidRuntime:E DEBUG:F libc:F | tail -60
  exit 1
fi
