#!/bin/sh
# Runs inside reactivecircus/android-emulator-runner (screen-proof.yml): pictures of the phone's screens at the
# owner's width — 360 dp (1080 px at 480 dpi) — in four looks (ScreenProofPhoneTest), then the nine languages at 85, 100
# and 150% text, day and night, six layout-heavy screens each (ScreenProofLangTest, 27 looks) and nine screens with
# the phone on its side (ScreenProofSideTest, two looks); all pulled to /tmp/screen-proof.
# One sh process, POSIX sh (see device-check.sh for why).
adb shell wm size 1080x2160
adb shell wm density 480
# The status bar in demo mode (23 Dec 2026, BC-2643): a screenshot has the status bar in it, and its clock, battery and signal
# changed with every run, so no two sets of phone pictures were alike. 12:00, full battery, wifi, no notification icons.
# Best effort: a picture is still taken if this image does not take the commands (the pictures then differ in that corner).
demo() { adb shell am broadcast -a com.android.systemui.demo "$@" > /dev/null 2>&1 || true; }
adb shell settings put global sysui_demo_allowed 1 > /dev/null 2>&1 || true
demo -e command enter
demo -e command clock -e hhmm 1200
demo -e command battery -e level 100 -e plugged false
demo -e command network -e wifi show -e level 4 -e mobile hide
demo -e command notifications -e visible false
# The device's own date held still (23 Dec 2026, BC-2644): dates and "Today" / "Yesterday" on the screens read the phone's clock, so
# the same code drew different words each day. A throw-away emulator (google_apis, rootable) is set to 15 Dec 2026 12:05 UTC with
# automatic time off; ScreenProofKit.now seeds from 12:00 of that day. Best effort: on an image that refuses `adb root` the
# date stays the real one and only the dates differ. toybox date: MMDDhhmmYYYY.ss
if adb root > /dev/null 2>&1; then
  adb wait-for-device
  adb shell settings put global auto_time 0 > /dev/null 2>&1 || true
  adb shell settings put global auto_time_zone 0 > /dev/null 2>&1 || true
  adb shell setprop persist.sys.timezone Etc/UTC > /dev/null 2>&1 || true
  adb shell date 121512052026.00 > /dev/null 2>&1 || echo "The device's date could not be set: the dates in the pictures are today's."
else
  echo "adb root is refused: the dates in the pictures are today's."
fi
gradle connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=com.innovation313.roshankhata.ScreenProofPhoneTest \
  --no-daemon --stacktrace > /tmp/screen_proof_output.txt 2>&1
rc=$?
tail -60 /tmp/screen_proof_output.txt
# The second proof (R9-B4): its own run and output file, so the first one's verdict is never hidden by it.
gradle connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=com.innovation313.roshankhata.ScreenProofLangTest,com.innovation313.roshankhata.ScreenProofSideTest \
  --no-daemon --stacktrace > /tmp/screen_proof_lang_output.txt 2>&1
rc2=$?
tail -60 /tmp/screen_proof_lang_output.txt
# Hudhud's sheet in every state it has (23 Dec 2026, BC-2742): checked that nothing stands on anything, and a picture of each. Last, for it
# sets the emulator's size itself.
gradle connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=com.innovation313.roshankhata.HudhudSheetOverlapOnDeviceTest \
  --no-daemon --stacktrace > /tmp/screen_proof_sheet_output.txt 2>&1
rc3=$?
tail -60 /tmp/screen_proof_sheet_output.txt
# One pull at the end: both runs' pictures are in Download/screen-proof (a second pull would nest the folder).
adb pull /sdcard/Download/screen-proof /tmp/screen-proof > /dev/null 2>&1 || true
ls -R /tmp/screen-proof 2>/dev/null
demo -e command exit
adb shell wm size reset
adb shell wm density reset
[ "$rc" -ne 0 ] && exit "$rc"
[ "$rc2" -ne 0 ] && exit "$rc2"
exit "$rc3"
