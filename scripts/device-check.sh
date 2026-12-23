#!/bin/sh
# Runs inside reactivecircus/android-emulator-runner (see instrumented.yml).
#
# Kept in a file, not in the workflow's `script:`, because that action splits
# `script:` on newlines and runs each line as its own `sh -c`. Here the whole
# file is one `sh` process, so it can be written normally.
#
# POSIX sh, not bash: no ${PIPESTATUS}, no [[ ]], no arrays.
#
# Two parts, both on the same booted emulator:
#   1. The written tests in app/src/androidTest — every screen opens, rotates,
#      goes to the background and back, with real rows in the ledger.
#   2. The monkey: thousands of random taps, swipes and typing across the whole
#      app, the way a hurried owner (or a child holding the phone) uses it.
#      Since 12 Oct it runs on the DEV build: the release code, after R8, as
#      the owner and Play get it. R8's failures are runtime failures (a class
#      renamed or removed that something still asks for), so the shrunk app
#      itself is what the monkey must walk through.
#      Written tests only go where someone thought to send them; the monkey
#      goes everywhere. It fails on a CRASH only — a slow emulator produces
#      false "not responding" reports, so those are counted, not failed on.

PKG=com.innovation313.roshankhata.dev
EVENTS=4000
SEED=313

# ---- 1. Written tests ------------------------------------------------------
# StoreScreenshotsTest is the Play listing's, run by screenshots.yml alone; ScreenProofPhoneTest and HudhudSheetOverlapOnDeviceTest by screen-proof.yml.
# The two keyboard tests need the soft keyboard shown; keyboard.yml runs them.
# The 3D posters' own log (and the renderer's), kept apart: when a still does
# not come back, this says which hero and at which step.
adb logcat -c
adb logcat -v time Poster3D:V Filament:V TestRunner:I BigBookPerf:I HudhudSpeed:I AndroidRuntime:E *:S > /tmp/poster3d_log.txt 2>&1 &
p3d=$!
gradle connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.notClass=com.innovation313.roshankhata.StoreScreenshotsTest,com.innovation313.roshankhata.KeyboardOnDeviceTest,com.innovation313.roshankhata.KeyboardDialogsOnDeviceTest,com.innovation313.roshankhata.KeyboardInvoiceSheetOnDeviceTest,com.innovation313.roshankhata.SignatureProofTest,com.innovation313.roshankhata.HudhudSheetOverlapOnDeviceTest,com.innovation313.roshankhata.ScreenProofPhoneTest,com.innovation313.roshankhata.ScreenProofSideTest --no-daemon --stacktrace > /tmp/instrumented_output.txt 2>&1
tests=$?
kill $p3d 2>/dev/null
tail -150 /tmp/instrumented_output.txt

# Urdu invoice pictures from PdfRtlOnDeviceTest, attached to the run so a
# person can look at the right-to-left layout, not only the assertions.
adb pull /sdcard/Download/rtl-proof /tmp/rtl-proof > /dev/null 2>&1 || true

# ---- 2. Monkey -------------------------------------------------------------
# The dev APK (R8, built by the step before the emulator, with the x86_64 code
# the emulator needs), fresh, as a new owner would get it. -g grants every
# runtime permission up front — a permission dialog belongs to another app,
# and the monkey is not allowed to leave ours, so it would stall on it.
apk=$(ls app/build/outputs/apk/dev/*.apk 2>/dev/null | head -1)
monkey=0
if [ -z "$apk" ]; then
  echo "No dev APK found for the monkey run" > /tmp/monkey_output.txt
  monkey=1
else
  adb install -r -g "$apk" > /tmp/monkey_install.txt 2>&1
  adb logcat -b all -c
  # --pct-syskeys 0: no HOME / call / volume keys, which only leave the app.
  # --ignore-timeouts: see above; ANRs are counted below instead.
  # Fixed seed: a crash found here can be replayed with the same taps.
  adb shell monkey -p $PKG -s $SEED --throttle 75 --pct-syskeys 0 --ignore-timeouts --ignore-security-exceptions -v $EVENTS > /tmp/monkey_output.txt 2>&1
  monkey=$?
  adb logcat -d -b crash > /tmp/crash_log.txt 2>&1
  # Android's own ANR reports, with every thread's stack at the moment the
  # app stopped answering. The monkey only says THAT a screen froze; this
  # says which line of our code the main thread was stuck on.
  adb shell dumpsys dropbox --print data_app_anr > /tmp/anr_traces.txt 2>&1
  if grep -q "// CRASH" /tmp/monkey_output.txt; then monkey=1; fi
  if grep -q "$PKG" /tmp/crash_log.txt; then monkey=1; fi
fi

anrs=$(grep -c "NOT RESPONDING" /tmp/monkey_output.txt 2>/dev/null)
echo "---- monkey: exit=$monkey  events=$EVENTS  seed=$SEED  anr_reports=${anrs:-0}"
tail -40 /tmp/monkey_output.txt

if [ "$tests" -ne 0 ]; then exit "$tests"; fi
if [ "$monkey" -ne 0 ]; then exit 1; fi
exit 0
