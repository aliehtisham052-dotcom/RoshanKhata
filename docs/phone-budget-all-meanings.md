# Phone budget for the all-meanings head, and the one-tap phone pack spec (WS8, 2 Dec 2026)

PROPOSED. Docs only, no app code. Feeds G2 (`docs/hudhud-gates-and-registry-01dec2026.md` line 23: speed/RAM/timeout limits "NOT DECIDED", to be set from a cheap-phone measurement; emulator figures do not count) and risk R7 of the parallel plan. Every phone limit below is a proposal until the owner's phone run (O8) exists.

Labels: VERIFIED = read from a file or computed here from a verified number. ASSUMPTION = not measured on a phone.

## 0. Facts first

| Fact | Value | Status |
|---|---|---|
| e5-small INT8 file (AVX2 PC build) | 118,086,396 B = 118.09 MB; tokenizer.json 17,082,800 B; sentencepiece.bpe.model 5,069,051 B | VERIFIED (`docs/e5-pc-results-hp-elitebook-01dec2026.json`) |
| Tokenizer parity, PC | 20/20 and 1,000/1,000 | VERIFIED; Android half NOT DONE |
| e5 speed, owner's laptop (i5-10310U), one sentence at a time | median 8.22 / 8.7 ms, p95 10.36 / 11.23 ms; one thread median 8.57 ms, p95 10.92 ms | VERIFIED, PC only |
| RAM, PC Python process | before model 902.9 MB, after load 1,036.0, after speed test 1,063.2, peak 1,125.1 MB; model's own share about 160 MB (1,063.2 - 902.9) | VERIFIED; the 1,125 MB includes Python and torch, so it is NOT a phone figure |
| Phone build of the INT8 file | `--arm64` build is a different file; size and speed not measured | MISSING |
| Phone figure of any kind for e5 | none | MISSING (g0 report s.8, R7) |
| Current engine | `sense.bin` 434,933 B; 6.36 ms median, p95 13.33 ms, max 189.8 ms, n=4,652, 2-core Linux runner (not a phone); app about 22 MB (13 Nov, not re-checked) | VERIFIED / old |
| Android-side e5 loading code | NONE in the repo: grep for onnxruntime / tflite / OrtEnvironment in all .kt/.kts/.gradle/.toml files finds nothing; no ONNX runtime dependency exists | VERIFIED (grep, 2 Dec) |
| How the existing learnt model loads | `RoshanKhataApp.kt:56-57`: `assets.open("hudhud/sense.bin").use { it.readBytes() }` into a Java byte array, decoded on first question (`HudhudSense.warmUp`, Home warms it up) | VERIFIED. This pattern is fine for 435 KB and must NOT be copied for 118 MB (a 118 MB Java array against the app heap limit) |
| Existing phone speed test | `app/src/androidTest/java/.../HudhudSpeedOnDeviceTest.kt`: reports p50/p95/p99, Java heap, cold model load, first question; REPORT ONLY; run over USB; 295-line sample asset `speed_sample.tsv` (every 4th held-out row); on CI it is an x86_64 emulator | VERIFIED. Times only `Hudhud.understand` (the current engine), not e5 |
| Main-thread rule in the sheet | question runs in `lifecycleScope` with `withContext(Dispatchers.Default) { understand(...) }` (`HudhudSheet.kt:796`); thinking pose after `THINK_AFTER_MS = 300` ms (line 1500); no timeout around `understand` today | VERIFIED |
| Owner's phone | Oppo Reno 11F (D9, 25 Nov) | VERIFIED (decision log) |
| Token report | `scripts/hudhud_token_report.py` is a REPORT of pieces per word and amount/name split share (tokenizer.json or chars); it measures tokens, not time or memory | VERIFIED |

## 1. Budget: 67-way head (plus field heads) vs the 5-way pilot

Key point (arithmetic, not a measurement): both use the SAME e5 backbone. The backbone's size, RAM and time are identical for 5 classes and 67. Only the small head differs.

Pilot = 4 money-direction meanings + `transaction_status` = 5 classes (`docs/archive/pilot-payment-intent-scope-01dec2026.md` line 36, D27). All meanings = 67 (label map has 67 rows, `docs/skill-map-all-meanings-01dec2026.md` line 129).

### 1.1 Added size (formula: parameters = hidden x classes + classes; bytes = parameters x bytes per weight)

Hidden = 384 (the e5-small sentence vector, VERIFIED in the runbook s.0).

| Head | Parameters | fp32 (4 B) | fp16 (2 B) | int8 (1 B, plus 4 B scale per class) |
|---|---|---|---|---|
| 5-way pilot: 384 x 5 + 5 | 1,925 | 7,700 B (7.7 KB) | 3,850 B | 1,945 B |
| 67-way: 384 x 67 + 67 | 25,795 | 103,180 B (103.2 KB = 0.103 MB) | 51,590 B | 26,063 B |
| Added by 67 vs 5: 25,795 - 1,925 | 23,870 | 95,480 B (95.5 KB) | 47,740 B | 24,118 B |

Field heads (ASSUMPTION about their design; the sizes follow the same formula):

| Field head | Classes | Parameters | fp32 bytes | Basis |
|---|---|---|---|---|
| Ambiguity flag: 384 x 7 + 7 | 7 (NONE, PAYER_PAYEE, PERSON, AMOUNT, STATUS, CURRENCY, OTHER) | 2,695 | 10,780 B | 7 values VERIFIED (`docs/label-schema-30nov2026.md` line 24); a sentence-level head is an ASSUMPTION |
| Slot tagger per token: 384 x 11 + 11 | 11 (BIO over NAME, AMOUNT, GOODS, WINDOW, UNIT + O) | 4,235 | 16,940 B | slot kinds VERIFIED (WS3 row); a BIO tagger on token vectors is an ASSUMPTION |
| Field heads together | | 6,930 | 27,720 B (27.7 KB) | |

Total head cost, 67-way plus the field heads: 103,180 + 27,720 = 130,900 B = 0.131 MB (fp32). That is 130,900 / 118,086,396 = 0.11% of the e5 file. The pilot's own head plus the same field heads: 7,700 + 27,720 = 35,420 B. So going from 5 to 67 classes adds 95.5 KB, the same figure as the table. Even in fp32 this is rounding error beside 118 MB. Size is decided by the backbone, not by the number of classes.

What actually drives size (arithmetic on VERIFIED files):

| Part | Bytes | Note |
|---|---|---|
| e5 INT8 model | 118,086,396 | `--arm64` file will differ, ASSUMPTION same order |
| tokenizer: sentencepiece.bpe.model | 5,069,051 | the app needs only one tokenizer file (runbook s.1); tokenizer.json is 17,082,800 |
| 67-way head + field heads (fp32) | 130,900 | above |
| ONNX runtime native library (arm64) | not measured | the runbook guesses 4 to 10 MB for the runtime: ASSUMPTION |
| Subtotal, SentencePiece route | 123,286,347 B = 123.3 MB before the runtime | |
| Subtotal, tokenizer.json route | 135,299,096 B = 135.3 MB before the runtime | |
| With the runtime guess (4 to 10 MB) | about 127 to 145 MB | matches the plan's C4 range (VERIFIED in the PC result doc); the runtime part is ASSUMPTION |
| App today | about 22 MB | old figure |
| Install size if e5 ships in the app | about 22 + 127 to 145 = about 149 to 167 MB | ASSUMPTION (INT8 weights barely compress, so download size is near install size). Store limits for an app this size were not re-checked here: check Play's current base-module / asset-pack limits before committing (open item) |

Because e5 is the size problem and not the head, one consequence for G2: the "size" limit should be on the whole model pack (e5 + tokenizer + head), not on the head.

### 1.2 Latency (P50 / P95 / P99), per sentence, warm

Compute of the head, by arithmetic: 384 x 67 = 25,728 multiply-adds for the class head. e5-small body: about 118 M - 96 M embedding = about 22 M weights used per token (VERIFIED parameter split in runbook s.1: embedding table 250,037 x 384 = about 96 M of about 118 M); for a 20-token sentence about 22 M x 20 = about 440 M multiply-adds (attention extra, ignored). Head share = 25,728 / 440,000,000 = 0.006%. So the head adds well under 0.1 ms on any phone (ASSUMPTION: derived from operation counts, not timed). The 5-way head is 1,920 multiply-adds: the difference between 5 and 67 classes is not measurable next to the backbone. The slot tagger runs the same arithmetic per token (about 20 x 4,224 = 84,480 multiply-adds), still negligible.

So phone P50/P95/P99 for the all-meanings model = phone speed of e5 itself plus the existing rules engine. Unknown today. A scaling guess only for planning (ASSUMPTION, not a target): a mid phone with 2 big plus 6 little cores may be 3 to 6 times slower than the i5 laptop: 8.2 ms x 3 to 6 = about 25 to 50 ms median.

### 1.3 RAM and cold start

| Item | What is known | Phone figure |
|---|---|---|
| Model's own memory | about 160 MB on the PC (1,063.2 - 902.9), VERIFIED; includes ONNX runtime buffers | MISSING |
| Head | 0.131 MB fp32 | negligible |
| Java heap | the model must not be read into a Java byte array (see s.0, `readBytes` pattern); ONNX runtime memory is native, outside the Java heap limit | ASSUMPTION |
| Cold start (first question after app launch) | not measured; current engine's cold decode is reported by `HudhudSpeedOnDeviceTest` ("model load ... cold") but for a 435 KB file | MISSING |
| What makes cold start long for e5 | reading 118 MB from an asset (if the asset is stored compressed it must also be inflated, and ONNX runtime needs a file path or bytes: a first-run copy to app storage would write 118 MB), then session creation | ASSUMPTION |

The 67 versus 5 difference in RAM and cold start is the head only, under 0.2 MB: zero for practical purposes. The pilot already carries the whole e5 burden; widening to 67 meanings does not make it worse. The decision that matters for the phone is whether e5 ships at all (C4) or a trimmed/other model (C3), and that is decided by the phone run below.

## 2. VERIFIED versus ASSUMPTION

| Statement | Status |
|---|---|
| e5 INT8 118.09 MB (AVX2); tokenizer sizes; parity 20/20 and 1,000/1,000 on PC | VERIFIED |
| Laptop median 8.2-8.7 ms, p95 10.4-11.2 ms; RAM model share about 160 MB; Python peak 1,125 MB | VERIFIED (PC only; the 1,125 is a Python process) |
| Head size formula and numbers (1,925 / 25,795 params; 7.7 KB / 103.2 KB / 95.5 KB added) | VERIFIED by arithmetic (hidden 384, class counts 5 and 67 from repo docs) |
| Head compute share 0.006% | arithmetic on a parameter split; per-token op count is an estimate |
| Field heads exist as sentence head (7) and tagger (11 tags) | ASSUMPTION (design not written yet; sizes scale linearly if it changes) |
| Phone speed, RAM, cold start, battery/heat, phone-build `--arm64` file size | MISSING |
| Android tokenizer parity | NOT DONE |
| ONNX runtime library size on arm64, loading from assets without a 118 MB Java array | ASSUMPTION |
| Play size limits for a 150 MB+ install | NOT CHECKED here |
| ANR: Android's input-dispatch timeout is 5 s; Play's bad-behaviour limits 0.47% overall / 8% per model (the latter is in the brief, VERIFIED in the gate doc line 26; the 5 s figure is general Android knowledge, not re-fetched in this session) | partly VERIFIED |
| Emulator figures count for G2 | NO (brief C15) |

## 3. Proposed G2 limits

All numbers are PROPOSED for the owner's yes, to be confirmed or changed after the owner's phone run, and before any candidate is timed (risk R8). Measured on the Oppo Reno 11F (or a cheaper phone if the owner has one), release-like build, charger unplugged, not on an emulator.

| Limit | Proposed value | Reason |
|---|---|---|
| Parity | Android = Windows on 100% of the golden vectors; tokenizer ids identical on the same 20 and 1,000 sentences (PC 20/20 and 1,000/1,000 already exist as the reference) | Already the G2 rule (plan s.10); the Android tokenizer half is not done |
| P50 per sentence, warm, e5 + heads + rules, off the main thread | 60 ms or less | Under about a tenth of the 300 ms the sheet waits before showing the thinking pose (`THINK_AFTER_MS`), so a normal answer never flickers; PC median is 8.2 ms, so 60 ms allows about 7x slower |
| P95 | 120 ms or less | Two times P50; a cheap phone's slow core still answers inside the 300 ms thinking threshold |
| P99 | 250 ms or less | Still under 300 ms; P99 was never recorded for the current engine (g0 report line 109), so the first phone run must record it |
| Maximum single call (not a percentile) | report it; no pass/fail | Max is dominated by GC and thermal events; the hard cut is the timeout below |
| Inference timeout (hard) | 1,500 ms for one question, then the app answers from the current rules engine (6.36 ms median) or asks a clarifying question, never guesses | 1.5 s is five times the thinking threshold and more than three times below Android's 5 s input-dispatch limit; a late model must degrade, not block |
| Cold start (first model load, off the main thread) | 3,000 ms or less to the first answer after app launch; app launch itself unchanged (the model load adds 0 ms before the first frame) | Loading starts after the first frame (as Home warms the current sense) and never on the main thread; during load the rules engine answers (it already works alone) |
| Warm model reload after the system trims memory | 3,000 ms or less | Same code path as cold start |
| RAM, model resident after load (PSS delta, `Debug.getMemoryInfo`) | 220 MB or less | PC model share is about 160 MB; 220 adds about 37% for the phone's different runtime; to be replaced by the real phone figure |
| RAM, app total PSS during a question | 450 MB or less | Keeps the app well below what a 4 GB phone gives a foreground app; ASSUMPTION about the owner's phone class, confirm the Oppo's RAM size in the pack output |
| Java heap growth during a question | 20 MB or less over the pre-question level | The model lives in native memory; any large Java growth means the 118 MB went through the Java heap, which must fail the pack |
| Memory pressure | on `onTrimMemory` at RUNNING_LOW or worse the model session is closed; the next question reloads within the cold limit | A resident 220 MB model must not make the app a low-memory-kill target |
| Size of the model pack (e5 + tokenizer + all heads, arm64 build) | report; proposed ceiling 145 MB | 145 MB is the top of the plan's own C4 range (VERIFIED in the PC result doc); the real arm64 file replaces it |
| Network during inference | zero calls, proved by the pack (below) and by the existing no-network guard | G2 wording "offline proof" |
| ANR | zero ANR and zero main-thread frames over 700 ms attributable to inference during the pack; 0 `StrictMode` violations in the debug pack | Play's overall limit is 0.47%; the owner's top priority; see section 5 |
| Errors | 0 exceptions over the whole pack | The existing speed test already fails on any throw |

## 4. One-tap phone test pack (spec only)

Goal: the owner taps one button on his phone and sees timings and memory. It reads no personal file and makes no call out. It never sends, saves or shows a sentence from his data; his data is not touched.

Where it lives (proposed, NOT written):

- Preferred: a debug-only screen. There is no `app/src/debug` source set today (`ls app/src` shows androidTest, main, test); the "debug tools" the app has are behind the seven-tap in About (`app/build.gradle` line 87 mentions them). The screen would be a new Activity in a new `app/src/debug/` source set (only in the debug build, absent from the Play AAB: it adds nothing to the release app), plus its manifest entry in `app/src/debug/AndroidManifest.xml`. A debug APK is a separate private APK that the owner installs next to nothing else; it must use a different application id suffix so it does not touch his real Roshan Khata data (the build file already has a "private dev/debug APK" path, lines 21 and 161; confirm the suffix before use).
- The measuring logic belongs in one pure Kotlin class in `shared/src/jvmSharedMain/kotlin/.../data/` (name proposed: `PhoneBudgetRun`), so the Windows laptop can run the same loop and report in the same format. Only the Android file reads (model asset, `Debug.getMemoryInfo`) are in `app/src/debug`.
- Alternative: the instrumented route, `HudhudSpeedOnDeviceTest` extended (it already prints p50/p95/p99, heap, cold load); it needs USB and Gradle, so it is not "one tap". Keep it for CI regression, use the debug screen for the owner.

What it does when tapped (each step with its own timing, all on a background thread):

1. Print the phone model, Android API, ABI, cores, total and available RAM (`ActivityManager.MemoryInfo`), and a line "EMULATOR / real device".
2. Record PSS and Java heap before anything is loaded.
3. Cold model load: time to open e5 + tokenizer + heads, from the app's own assets only, then PSS and Java heap after. The model must be opened without copying the file into a Java array (memory-mapped file or file path); the pack records the Java heap growth to prove this.
4. Warm-up: 30 untimed sentences (the same size as the existing test's warm-up).
5. Timed run: 300 built-in invented sentences, one at a time, each timed with `SystemClock.elapsedRealtimeNanos()`. Print n, P50, P95, P99, max, mean. Repeat once with all CPU threads, once with one thread (the PC run reported both).
6. Peak PSS and peak Java heap sampled every 16 sentences, as the existing test does.
7. Timeout drill: run 20 sentences under the 1,500 ms timeout, plus one deliberately delayed call (a sleep inside the worker) to prove the app falls back to the rules engine and the main thread stays free; print "fallback taken: yes/no, main thread longest gap: N ms".
8. Main-thread watchdog during the whole run: a `Choreographer`/handler heartbeat that records the longest main-thread gap; print it. Pass line: no gap over 700 ms.
9. Tokenizer parity: tokenize the 20 fixed sentences of the PC run on the phone and print how many produce the same ids as the PC reference file bundled as a small asset (this closes the "Android half" of P0-8).
10. Network proof: before the run, record `TrafficStats.getUidTxBytes/getUidRxBytes` for the app's uid; after, print the difference ("bytes sent/received during the run: 0 / 0"). Any non-zero value fails the pack. The pack itself holds no INTERNET-using code and does not ask for any permission beyond what the debug APK already has.
11. Battery/heat: print `BatteryManager` temperature and battery level before and after (two lines), so a thermal slowdown is visible.

What the sentences are: a fixed list of about 300 invented sentences written into the pack's own source (or a bundled asset file inside the debug APK), in the nine languages of the held-out set, with invented names and goods only (the existing test fills `{NAME}`/`{ITEM}` with made-up values). It must NOT read the Khata database, contacts, SMS, photos, `Documents`, the sealed Test A file or reserve R, nor the 50-situation file, and must not read `speed_sample.tsv` copied from a protected set. Recommendation: build the list fresh from the K2 invented frames or from the already-public held-out sample (every 4th row, `scripts/hudhud_speed_sample.py`), never from a sealed set; a path check like `hudhud_paths.py` should reject any protected name.

What it prints and saves:

- On screen, a short text block of about 25 lines (see the example below), selectable.
- A single text file `phone-budget-run.txt` in the app's own private cache, 3 to 4 KB, containing only: the device line, the timings, the memory numbers, the parity count, the network byte counts, the main-thread longest gap, the app and model build ids. No sentence, no name, no database content, no phone number, no account, no location, no device serial or IMEI. Sharing is a manual "Copy text" button; nothing is sent automatically. The owner pastes the block to Claude.
- No sentence is logged. The existing speed test logs counts and times only; the pack follows the same rule, and writes failures as "sentence #N failed" with a count, never the text.

Example of the printout (the numbers below are placeholders to show the shape, NOT results):

```
PHONE BUDGET RUN (model pack v?, 2 Dec 2026)
device: <model>, Android <api>, arm64-v8a, 8 cores, RAM <x> MB, real device
before load: PSS 0 MB, Java heap 0 MB
cold load: 0 ms; PSS +0 MB; Java heap +0 MB
timed: n=300 P50 0 ms, P95 0 ms, P99 0 ms, max 0 ms (all threads)
timed: n=300 P50 0 ms, P95 0 ms, P99 0 ms, max 0 ms (one thread)
peak PSS 0 MB; peak Java heap 0 MB
timeout drill: fallback taken yes; longest main-thread gap 0 ms
tokenizer parity: 20/20
network bytes: sent 0, received 0
battery: 0 C -> 0 C
LIMITS: P50 <=60 pass/fail ... (each line from section 3)
```

Privacy statement the owner can rely on (to be shown on the pack's first screen): "This test uses only invented sentences built into the app. It reads none of your files or data and sends nothing out."

## 5. ANR risk (the owner's top priority)

Rules for the all-meanings model (proposed, to be written into the G2 build):

1. Inference never runs on the main thread. Today the current engine already runs on `Dispatchers.Default` in `HudhudSheet` (line 796). The e5 call must use the same pattern, or a dedicated single-thread executor so two questions never run the model concurrently (an ONNX session is not something to share carelessly: one session, one worker).
2. Model load (118 MB) is never in `Application.onCreate` and never on main. `RoshanKhataApp.kt:50-57` currently only registers a lazy reader (nothing read there); keep that rule: register, and load after the first frame or on the first question, off the main thread.
3. Stated timeout: 1,500 ms for one question, enforced with `withTimeoutOrNull(1500)` around the worker call (the sheet already imports `withTimeoutOrNull`, line 63). Because a blocked native call is not cancelled by a coroutine timeout, the worker must be a separate thread whose result is simply dropped when late; the late result is discarded and the question is answered by the rules engine or a clarifying question. Android's input dispatch limit is 5 s (general knowledge, not re-fetched): 1.5 s leaves a wide margin even if the UI thread waits for the answer.
4. The UI thread only posts the question and renders the answer; the thinking pose already appears after 300 ms.
5. The result of a timed-out question never becomes a write: it must follow the existing rule that an unsure reading asks, never guesses (the sheet's `catch` branch already falls back to `HudhudBook.failed`).
6. Nothing in the model path takes a lock that main also takes (the lessons of `docs/anr-audit-24nov2026.md`: its 12 findings were about main-thread I/O and locks; that audit was NOT device-tested).
7. A memory-pressure handler (s.3) so the OS does not kill the app while the model is resident.
8. Pack evidence: the longest main-thread gap during the run, a `StrictMode` run in the debug pack (thread policy detecting disk reads and slow calls on main), and a real-device ANR count of 0. The real Play ANR rate comes only after release (28-day vitals): the pack proves absence of main-thread blocking, not the Play figure.
9. Regression: a Kotlin test (desktop/JVM) that asserts the model entry point is never called with a main-thread dispatcher marker, and a bug-class register row with its test (the owner's standing rule), added when the code exists.

## 6. What stays open

- The phone run itself (O8, owner, about 15 minutes ASSUMPTION): nothing in section 3 is final until it exists.
- `--arm64` quantised file and its SHA-256 (the PC file's SHA-256 was never recorded).
- Where the model file lives (asset stored uncompressed vs first-run copy) and Play's size limits for a 150 MB app.
- Field-head design (the sizes above assume a 7-way sentence head and an 11-tag tagger).
- The token report (`scripts/hudhud_token_report.py`) is useful before the phone run: it says how many pieces a name or amount splits into with the real `tokenizer.json`; it gives no time and no memory, so it does not replace the pack. It must be run only on invented rows.
- Recommendations: (1) decide size and ANR limits before any candidate is timed (R8); (2) record P99 of the current engine in the first phone run so the new model is compared with its own baseline; (3) run the pack on the cheapest phone the owner can borrow too, because the G2 wording says "cheap physical phone", and the Oppo Reno 11F is mid-range (ASSUMPTION about its class).
