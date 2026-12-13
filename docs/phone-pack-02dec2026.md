# The one-tap phone test pack, built (2 Dec 2026)

Built from `docs/phone-budget-all-meanings.md` section 4 (the pack) and section 5 (ANR rules). CI only: no Android file was
compiled here (the shared loop and its test were, with Gradle's own Kotlin compiler, lesson 93). Nothing was run on a phone.

## 1. Facts checked first (2 Dec 2026, branch kmp-desktop-16, HEAD 516152d)

| Fact | Value | Where it was read |
|---|---|---|
| e5 model or tokenizer in the app's assets | **None.** `app/src/main/assets` holds 10 files: `hudhud/sense.bin` (434,933 bytes), `poster3d/*` (8), `roshan_logo.png`. No `.onnx`, `.tflite`, `tokenizer.json` or `sentencepiece.bpe.model` | `find app/src/main/assets` |
| ONNX / TFLite runtime | None: no `onnxruntime`, `OrtEnvironment` or `tflite` in any .kt, .kts, .gradle or .toml | grep |
| Decision | The pack measures the **current** engine (`Hudhud.understand`: rules + `sense.bin`) as the baseline (spec s.6, recommendation 2). It prints `e5 model in this APK: no; NOT measured` and never calls the baseline the model's figures. The future model plugs in as a second `PhoneBudgetRun.Engine` (hook described in `CurrentEngine`'s comment) | |
| Which build is the owner's kmp-test APK | **The `dev` build type**, not debug: `build.yml` runs `gradle assembleDev -PversionCodeOverride=… -PsideBySide=true` and a `kmp-*` branch uploads it as `RoshanKhata-kmp-test.apk` to the `kmp-test` pre-release | `.github/workflows/build.yml` lines 193-222, 388-398 |
| What `dev` is | `initWith(release)`: R8 and resource shrinking on, `applicationIdSuffix = ".dev"`, launcher name "Roshan Khata TEST", `DEV_TOOLS = true`, ARM only | `app/build.gradle.kts` |
| What the Play bundle is | `release` (`aab.yml`: `gradle bundleRelease`), `DEV_TOOLS = false` from defaultConfig | `app/build.gradle.kts`, `.github/workflows/aab.yml` |
| Consequence | The spec's "debug-only source set" would NOT reach the owner. The pack lives in a new source set `app/src/devtools`, added to **dev and debug only**; release and main never see it | |
| The existing door | About → seven taps on the version line (`AboutActivity`, `if (!BuildConfig.DEV_TOOLS) null`) | `AboutActivity.kt` |

## 2. Where the pack lives

| File | What it is |
|---|---|
| `shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/data/PhoneBudgetRun.kt` | The measuring loop, pure Kotlin (no Android): the 300 invented sentences, the timed passes, percentiles, peaks, the 1,500 ms `Deadline`, the limits and the text block. Windows can run the same loop with its own `Probe` |
| `app/src/devtools/java/com/innovation313/roshankhata/devtools/PhoneBudgetActivity.kt` | The screen: privacy text, Start test, the block, Copy text; the main-thread heartbeat and StrictMode for the run |
| `app/src/devtools/java/com/innovation313/roshankhata/devtools/PhonePackParts.kt` | `PhoneProbe` (the Android reads: clock, PSS, Java heap, TrafficStats, battery, device line) and `CurrentEngine` (the engine as Hudhud's sheet asks it) |
| `app/src/devtools/AndroidManifest.xml` | The screen's entry, not exported, no permission |
| `app/build.gradle.kts` | `sourceSets { for (withPack in listOf("dev", "debug")) … }` |
| `app/src/main/java/com/innovation313/roshankhata/AboutActivity.kt` | The seven-tap dialog is now a list: the pack first, then the two big-book items; the pack is opened **by name** (`PHONE_PACK` string), so main code never refers to its class |
| `app/src/main/res/values*/strings.xml` (9 files) | `phone_pack_title`, `_privacy`, `_start`, `_running`, `_copy`, `_copied`, `_done` |
| `scripts/check_phone_pack.py`, `scripts/test_check_phone_pack.py` | The build/source check and its self-test (Strings job); `--bundle` mode in `aab.yml` (absent, blocking) and `build.yml` (present, reported) |

## 3. How the owner opens it (one step at a time; wait for "ho gaya" before the next)

1. Install the newest **RoshanKhata-kmp-test.apk** (the one link the session gives). It opens as **Roshan Khata TEST**, beside the Play app; it does not touch the Play app's books.
2. Open **Roshan Khata TEST**. On Home, tap the menu button in the top corner (its name is **More**, Roman Urdu **Mazeed**).
3. Tap **About** (Roman Urdu **Taaruf**).
4. Tap the line **Version 1.2.0** under the app's name **seven times**, quickly.
5. A list titled **Debug tools** opens. Tap the first line: **Phone speed test** (Roman Urdu **Phone ki raftaar ka test**).
6. Read the two lines at the top (Roman Urdu and English): the test uses only invented sentences, reads none of your files and sends nothing. Plug the charger OUT. Tap **Start test** (Roman Urdu **Test shuru karein**).
7. Keep the screen open. The line under the button counts the steps (1/9 … 9/9). About 1 to 3 minutes (the first 10 seconds after the load are an idle wait on purpose: do not touch the phone); the timed pass stops itself at 2 minutes.
8. When it says **Done** (Roman Urdu **Mukammal**), tap **Copy text** (Roman Urdu **Text copy karein**) and paste the WHOLE text in the chat, all lines. The lines to look at: **cold load**, **first question after load**, **native heap**, and the **network** lines.
9. For the strongest network proof run the test twice if you can: once as usual, once with **airplane mode ON** (Wi-Fi and mobile data off), and paste both. With airplane mode ON nothing can leave the phone at all; with it OFF the figure is only a counter of the app's uid.

## 4. What it prints (shape only; the numbers below are placeholders, NOT results)

```
PHONE BUDGET RUN v1 (pack 2 Dec 2026)
device: OPPO <model>, Android <api>, arm64-v8a, 8 cores, RAM <x> MB (free <y> MB), real device
engine: current: rules + sense.bin (Hudhud.understand); with sense
e5 model in this APK: no; NOT measured. The figures are the current engine's (baseline)
before load: PSS 0.0 MB, Java heap 0.0 MB, native heap 0.0 MB
cold load: 0.0 ms; PSS 0.0 MB; Java heap +0.0 MB; native heap +0.0 MB
first question after load: 0.0 ms (timed once, right after the load, before any warm-up)
timed: n=300/300 P50 0.0 ms, P95 0.0 ms, P99 0.0 ms, max 0.0 ms, mean 0.0 ms (all threads)
timed (one thread): n/a, this engine reads on one thread
peak PSS 0.0 MB; peak Java heap 0.0 MB; heap growth 0.0 MB; peak native heap 0.0 MB
timeout drill: 20/20 in time; late call: fallback taken yes, late result dropped yes, waited 0.0 ms
main thread longest gap: 0 ms
StrictMode (main thread): 0 violations
tokenizer parity: n/a (no tokenizer in this APK)
network bytes, timed passes only (the app's uid): sent 0, received 0; idle 10 s: sent 0, received 0; passes minus idle: sent 0, received 0
network proof: run with airplane mode ON for the strongest proof; with it OFF this is only a counter of the app's uid
battery: 0.0 C 0% -> 0.0 C 0%
errors: 0
LIMITS (proposed G2, applied to this engine as its baseline):
 P50 <= 60 ms: pass
 P95 <= 120 ms: pass
 P99 <= 250 ms: pass
 cold load <= 3000 ms: pass
 Java heap growth <= 20 MB: pass
 app PSS <= 450 MB: pass
 main-thread gap <= 700 ms: pass
 timeout fallback: pass
 network passes minus idle 0 / 0: pass
 StrictMode 0: pass
 errors 0: pass
VERDICT: PASS (11/11 counted)
```

Steps on the background thread: (1) device line and battery before; (2) PSS, Java heap and native heap (`Debug.getNativeHeapAllocatedSize`) before; (3) cold load: `sense.bin` re-read from the app's own asset exactly as `RoshanKhataApp` does, decoded, the help pages built; then the first question after the load, timed once, before any warm-up (its own line, next to the cold load); (4) the 10-second idle baseline: the app's uid byte counters read, 10 s of nothing, read again; (5) 30 untimed warm-up sentences, then 300 timed one at a time (`SystemClock.elapsedRealtimeNanos`), PSS, Java heap and native heap sampled every 16; the byte counters are read right before the first and right after the last TIMED sentence of each pass (warm-up and samples are outside) and the passes' deltas added; (6) the one-thread pass (n/a for this engine); (7) the drill: 20 sentences under 1,500 ms each, then one call that sleeps 2,000 ms on its worker first (it must time out, the fallback answers, the worker is replaced), then one more call that must be in time; (8) tokenizer parity (n/a); (9) battery after. The main thread only draws, beats every 16 ms (the longest gap between beats is printed) and runs under a StrictMode thread policy (disk reads/writes, network, custom slow calls) counted on Android 9+.

A limit the phone cannot measure prints `n/a` and is not counted as a pass (network counters UNSUPPORTED, native heap unreadable, StrictMode count below Android 9). The limits are the spec's PROPOSED G2 numbers for the future model; on the current engine they are a baseline reading, not a gate.

The same block is saved as `phone-budget-run.txt` in the app's private cache (`cacheDir`), overwritten by each run. Nothing is sent: Copy text puts it on the clipboard only when tapped.

## 5. Privacy proof

- **Sentences:** 300 built into `PhoneBudgetRun.SENTENCES`: 12 frames per language written for this pack × 9 languages (en, ur-Latn, ur, sd, fa, ar, hi, bn, id) × 3 fillings, taken in turn so the warm-up spans every language. Names and goods are invented (`Zarnosh Mart`, `Chandni Atta`… in each script); the only phone numbers are `0300 0000001`-`3`. The engine's book is 1,000 invented names (the on-device speed test's pairs). Not read: the Khata database, contacts, SMS, photos, shared files, preferences, `speed_sample.tsv`, the held-out set, the sealed Test A file, reserve R, the 50-situation file. The help pages Hudhud matches against are the app's own strings (`HudhudBook.topics`), not the owner's data.
- **What leaves the loop:** numbers, the device line and words written in code. A failure is "#N ClassName" (never the exception's message). `Sentence.toString()` shows the length, not the text. The device line is cut to letters, digits and `._-+()/`, one line, 40 characters; the `Device` type has no field for a serial, IMEI, account, number or place.
- **Network:** the pack holds no network code (test below) and reads `TrafficStats.getUidTxBytes/RxBytes` for the app's uid: over a 10-second idle baseline, and over the timed passes only. The report prints both and the difference (passes minus idle); a difference above 0 fails the line, and `n/a` (TrafficStats returns -1) is never a pass. **Airplane mode ON is the strongest proof** (nothing can leave the phone); the counter alone, with the network on, can only show that the app's uid moved no more bytes than it does idle. Limit: the counter is the whole app's uid, so a live-sync round or update check running at the same time would show here; the pack itself sends nothing.
- **Files:** exactly one write, `File(app.cacheDir, FILE_NAME)`; exactly one asset read, `hudhud/sense.bin`; `assets.list` reads names only (to say whether model files exist).
- **Not in the Play build:** see section 7.

## 6. Tests

| Test | What it holds | Result here |
|---|---|---|
| `PhoneBudgetRunTest` (shared/src/jvmSharedTest, 13 tests) | exact nearest-rank P50/P95/P99 on 1..100, 1..10, one value, none; a whole run on a made-up clock (P50 50, P95 95, P99 99, max 100, load 40 ms, heap growth 28 MB → FAIL line); no sentence, name, goods, exception message or phone number in the block when the engine throws with the sentence in its message; a model name with a newline and control characters stays one cleaned line; `Deadline`: an uninterruptible late call gives up at the timeout, the fallback answers, the next call is in time, a throwing call falls back; the drill inside a run; network/main-gap/StrictMode FAIL lines and `n/a` never a pass; the first question timed once before the warm-up (77 ms on a made-up clock, `n/a` with no sentence); native heap before/after/peak and `n/a`; network passes minus idle (delta arithmetic, -1 as null, a pass and a FAIL run); a load that throws says only its class; 300 sentences, 9 languages ≥ 33 each, unique, no placeholder left, only `0300 000000x` numbers, no protected word; the pack's sources hold none of 40 refused names (book, contacts, SMS, storage, prefs, ids, location, network, sealed/held-out files) and only the one cache file and the one asset | **OK (10 tests)** with Gradle's own Kotlin 2.0.21 compiler; also through `scripts/shared_harness/run.sh` with the two files as extras: 93 classes, **OK (1054 tests)** |
| `scripts/test_check_phone_pack.py` (14 tests) | the real tree is clean; plants in a copy: release or main in the loop, the folder added to main elsewhere, release turning DEV_TOOLS on, the main manifest declaring the screen, main code importing the pack, shared code naming a pack class, About opening the class directly, About's door without DEV_TOOLS, a pack file outside its folder, a permission or an exported screen in the pack manifest, the aab/build steps removed; bundle mode on made-up archives (UTF-8 and UTF-16 manifests, dex marks, the shared loop alone) | **OK (14 tests)** |

Mutants (each planted in a mirror copy, never in the repository):

| Mutant | Verdict |
|---|---|
| M1 percentile rank off by one; M2 floor for ceil | killed, killed |
| M3 error line carries the exception message; M4 `Sentence.toString` shows the text | killed, killed |
| M5 no timeout; M6 late worker kept (the next call queues); M16 no fallback on timeout | killed, killed, killed |
| M7 network bytes not compared; M11 "not counted" taken as a pass; M8 main-gap limit 7,000 ms | killed, killed, killed |
| M9 device model not cleaned; M10 peak heap not sampled; M12 a failed load passes its line; M13 a placeholder left unfilled | killed ×4 |
| M14 the phone pack names KhataDatabase; M15 a second file in `filesDir` | killed, killed |
| S1-S5 in `check_phone_pack.py` (release allowed in the loop, dex not read, About's door, the import rule, the permission rule) | killed ×5 |

**21 of 21 killed, 0 survivors.** M6 first survived in thought: a sleeping late call is interrupted by `cancel(true)`, so a kept worker still frees in time; the test now waits uninterruptibly, as a blocked native call does, and kills it.

All 37 checks of `.github/workflows/strings.yml` pass locally; the new step (`check_phone_pack.py` and its self-test) is the 38th.

## 7. What CI must prove (not provable here)

1. `testDebugUnitTest` and `assembleDev` compile `app/src/devtools` (the debug and dev variants include it): the Android files were never compiled here.
2. `:shared:desktopTest` runs `PhoneBudgetRunTest` green (Gradle's working folder is `shared/`; the test finds `../app/src/devtools` from there).
3. `build.yml`, step "The phone test pack is in the dev APK": `check_phone_pack.py --bundle out/RoshanKhata-latest.apk --expect present` finds the activity in the manifest and `phone-budget-run.txt` in the dex. Reported only (`continue-on-error`), so a miss never holds the APK back: read its annotation.
4. `aab.yml`, step "The phone test pack is not in the Play bundle" (blocking): no `PhoneBudgetActivity` in the bundle's manifest, no `phone-budget-run.txt` and no `PHONE BUDGET RUN` in its dex. The last one also proves R8 dropped the unreachable shared loop. If it ever fails, the bundle is not uploaded.
5. On the owner's phone (O8): the run itself, the StrictMode count, the heartbeat, TrafficStats and the battery lines. None of these was seen.

## 8. Limits

- It measures the current engine only; e5 is absent, so cold load, RAM and parity of the model stay MISSING (spec s.0). The one-thread pass and tokenizer parity print n/a until a model engine exists.
- The drill's fallback for the current engine is a clarifying question (no reading): the current engine IS the rules engine. With e5 the fallback will be the rules engine.
- The 1,500 ms drill models the worker rule of spec s.5.3 inside the pack; Hudhud's sheet still has no timeout around `understand` (HudhudSheet.kt is another agent's file; not changed). The spec's s.5.9 regression test (the model entry never on a main dispatcher) waits for the model code.
- TrafficStats counts the app's whole uid; a non-zero value names that limit in the block.
- PSS is `Debug.getMemoryInfo` (tens of ms per call, sampled between sentences, outside the timed window).
- A turned screen keeps the run (`configChanges`, and the process holds the last block); a killed process loses it.
- The pack is reachable on any dev or debug APK, including the debug APK the instrumented tests build; it is never started unless "Start test" is tapped.
