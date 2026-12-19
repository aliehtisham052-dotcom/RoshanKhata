# Optional on-device model: safety and release design (master plan v2, track F), 19 Dec 2026

DESIGN ONLY. No code is written until gate G (master plan v2 section 6) passes for one contender. Every name, amount and sentence
here is invented; the app and the assistant are never named to an outside AI or in a web search (none was). Branch `v2-f` from
`kmp-desktop-16` e45930ef.

Fixed by the owner (master plan v2 s.1, s.5): base app about 24.5 MB with NO model and NO native runtime; model at most about 0.5 GB
plus exactly ONE runtime (llama.cpp for the Qwen route XOR ONNX Runtime for the encoder route, chosen by gate G), as a separate,
owner-chosen download; read-only (no write path); Kotlin validates every output (constrained JSON, the existing ~65 meanings, slots
as text spans that Kotlin resolves, figures only from typed engine functions); rules + perceptron (`sense.bin`) stay the permanent
fallback. The C-ladder in `docs/hudhud-gates-and-registry-01dec2026.md` s.2 (C4/C5: "May it decide a money entity? No") still holds.

## 0. The delivery decision (checked on Google's pages first; it shapes every section below)

Web facts, read 19 Dec 2026 through the web-fetch tool (some answers came from stored copies dated 18 Dec 2026):

| # | Fact | Source (name only) | Status |
|---|---|---|---|
| W1 | "an app may not download executable code (such as dex, JAR, .so files) from a source other than Google Play". An exception covers code that "runs in a virtual machine or an interpreter" with indirect access to Android APIs (JavaScript in a webview is the example) | Google Play policy "Device and Network Abuse", Full Policy block | VERIFIED 19 Dec |
| W2 | The same policy page does not mention models, weights or data files | same | VERIFIED 19 Dec (absence) |
| W3 | Play for On-device AI is "beta"; an AI pack holds models only, "Java, Kotlin, and native libraries are not allowed" in it; the inference runtime goes in the base module or a feature module, which can use the same delivery and device targeting | Android Developers, "Play for On-device AI (beta)" | VERIFIED 19 Dec |
| W4 | AI pack up to 1.5 GB (compressed download size); delivery `install-time` / `fast-follow` / `on-demand`; downloads over 200 MB on a non-Wi-Fi connection need user consent; "at no additional cost"; AGP 8.8+ (8.10.0+ for device targeting); library `com.google.android.play:ai-delivery` (0.1.1-alpha01 shown) | same | VERIFIED 19 Dec |
| W5 | On-demand feature modules: load native code after install with ReLinker (recommended) or `SplitInstallHelper.loadLibrary`; `deferredUninstall` removes a module "in the background as needed"; `REQUIRES_USER_CONFIRMATION` "most commonly" when the app was not installed through Google Play; `APP_NOT_OWNED` for deferred installs of such apps; local test with `bundletool build-apks --local-testing`; no size limit stated | Android Developers, "Configure on-demand delivery" (feature delivery) | VERIFIED (stored copy 18 Dec) |
| W6 | Data safety: "collect" means transmitting data off the user's device; user data "only processed locally on the user's device and not sent off device" need not be disclosed as collected | Play Console Help, "Provide information for Google Play's Data safety section" | VERIFIED (stored copy 18 Dec) |

Which category each file falls in:
- **The runtime** (`libllama.so` + `libggml*.so`, or `libonnxruntime.so` + its JNI lib) is native executable code: by W1 it may come
  ONLY from Google Play. A GitHub-hosted `.so` for the Play build is ruled out.
- **A GGUF or ONNX model file** is weights (data) read by the runtime; W1 lists dex/JAR/.so and W2 shows models are not named. So a
  model hosted outside Play is NOT forbidden by the policy's text. This is our reading of an absence, not a statement by Google:
  UNVERIFIED as a ruling. (An ONNX graph is still data: ONNX Runtime executes only its own built-in operators; no custom-op library
  is ever loaded.)

**Decision (one, final).** Phone (Play build): the runtime is an **on-demand Play feature module** `:modelruntime` (arm64-v8a only);
the model is an **on-demand AI pack** `modelpack`. Both come from Google Play, signed by Play, free, no host of ours to run. Our own
free host (GitHub Release, already used for `live.json`, `kmp-test`, `desktop-test`) is NOT used for the phone model even though the
policy text allows it, because the AI pack is free, removes a download/resume/host stack we would otherwise build and test, and keeps
one delivery path. Desktop (MSI, outside Play): runtime DLL + model from a GitHub Release tag `model-pack`, signed manifest (s.7).

Consequences: AGP must be 8.8+ (8.10.0+ only if device targeting is used; not needed); `ai-delivery` is alpha and the AI pack
feature is beta (risk R1, s.12). The owner's sideloaded test APK (kmp-test) cannot exercise the Play delivery path (BC-1501): testing
of the real path goes through Play internal testing or internal app sharing.

## 1. Feature flag, default OFF, per-device switch, remote kill switch

- **Three locks, all must be open** for the model to run: (a) build flag `MODEL_ROUTE` (`none` | `llama` | `onnx`; `none` until G
  passes, so a release can carry no model code path at all); (b) per-device owner switch in Settings > Assistant > "Smart understanding
  (optional download)", default OFF, stored in the existing app prefs, never synced to another device or backup; (c) remote word.
- **Remote kill switch** reuses `LiveControl` (`shared/.../data/LiveControl.kt`: one `live.json` on the GitHub `live-control`
  release, read at most every 6 h, 8 s whole-read deadline, 16 KB cap, keeps the last known word on no answer). New keys, read in the
  same fetch: `"model": false` stops the model everywhere; `"model_block": ["<sha256>", ...]` blocks named model or runtime hashes;
  `"model_min": <int>` blocks manifest versions below it. Absent key = allowed (as `seal` today), so every published `live.json`
  reads as before.
- **Fail direction.** Any doubt goes to the old engine, never to "no answer": kill word true, hash blocked, parse error of the model
  keys = model off, rules + perceptron answer. A device that has never read the file is not a risk, because the download itself (s.7)
  requires a successful read of `live.json` in the same session.
- Failure modes: stale word on an offline phone (accepted; it can only keep the model ON for an owner who already chose it, and every
  output is still validated); `live.json` 404 (= stop nothing, as today). Tests: parse of each key (true/false/absent/garbage) in
  `LiveControlFetchTest` style; switch OFF => zero model calls (a counting fake runtime); kill true mid-session => next question goes
  to the old engine.

## 2. Shadow mode and promotion

- **Shadow** (the first state after download): the old engine answers and is shown; the model runs on the same question afterwards on
  the model thread (s.4), its validated result and the old engine's reading are written to a local file `model_shadow.tsv` in app-private
  storage: time, meaning by each, agree yes/no, validator verdict, latency ms, peak RSS. The QUESTION TEXT is NOT stored by default; it
  is stored only if the owner turns on "keep my questions for checking" (default off). Never shown, never sent, not in any backup
  (excluded from Drive/file backup and from the desktop copy). "Clear" button; auto-trim to the last 500 rows.
- **Promotion to "model answers"** needs ALL, on this device: at least 200 shadow questions over at least 7 days; validator-invalid
  rate <= 2%; disagreement reviewed by the owner on a summary screen (counts only unless he opted to keep text); wrong money side 0 in
  the rows he marked; p95 latency <= 8 s; zero crashes of the model process; then his tap "use it". Fleet promotion (s.12) uses the
  same numbers from the owner's and testers' phones, reported by them by hand (nothing is uploaded).
- **In "model answers"** the order is: rules first for money side and negation (C-ladder: model never decides side, amount, person);
  model proposes meaning + spans; Kotlin validates; on disagreement with the rules on side or amount => CLARIFY (2-3 taps).
- Tests: shadow writes nothing visible (UI golden unchanged with shadow on); shadow file contains no text with the opt-in off; file
  absent from every backup codec output (`BackupCodec` test); network-call count 0 during a shadow answer (the v1 hard-zero gate
  "a network call during a text answer").

## 3. Rollback

- **One tap**: "Use the old assistant" in the same Settings row; takes effect on the next question; the files stay (re-enable is
  instant). A second button "Delete download" (s.7).
- **Automatic fallback, per question**, to rules + perceptron, the answer shown without delay and without an error message:
  timeout (s.4), native crash or process death (s.5), output that fails the JSON grammar or the validator (unknown meaning, span not in
  the text, figure-like text, a slot type mismatch), RAM below the floor (s.4), file hash mismatch at load (s.7).
- **Automatic switch-off, per device** (sticky until the owner turns it on again, with a one-line notice): 3 native crashes in 24 h,
  or 5 timeouts in a row, or a crash during model load twice. Counters in prefs, written before each inference starts ("in flight"
  marker), so a crash that kills the whole process is still counted at the next start.
- Tests: each fallback cause injected by a fake runtime (sleep, throw, garbage JSON, a span outside the text, a "figure" in output);
  the in-flight marker counts a killed process; three crashes => switched off and the notice string exists in 9 locales.

## 4. Timeout, cancel, one at a time, idle unload, background, thermal and battery

- **Hard timeout 12 s** wall clock per question (master plan s.6), measured from submit. At 12 s the old engine's answer is shown
  (it is computed first anyway, about 5 ms) and the native job is cancelled.
- **Cancel that really stops native work**: llama.cpp route: the decode loop is ours (token by token, at most 64 tokens of JSON), and
  checks an atomic cancel flag between tokens; llama.cpp's abort callback is set too. ONNX route: `RunOptions.setTerminate(true)`
  (ONNX Runtime run-level terminate). Both: if the native call has not returned 2 s after cancel, the model process is killed (s.5);
  that is the backstop, not the plan. The user's "Cancel" chip does the same.
- **One inference at a time**: a single-thread executor with a queue of length 1; a new question cancels the queued one; the model
  never runs two prompts at once. Threads: 4 at most (`min(4, big cores)`).
- **Unload on idle**: model freed after 120 s without a question, and at once on `onTrimMemory(RUNNING_LOW or worse)` and on
  app-to-background. Load is lazy at the first question after the assistant screen opens (pre-warm only while that screen is open).
- **No inference in the background**: allowed only while the assistant screen is resumed (lifecycle `RESUMED`); leaving it cancels.
  No WorkManager job ever runs the model.
- **Guards before each load/inference** (all read off the main thread): `ActivityManager.isLowRamDevice` true => model refused on
  this device; total RAM < 3 GB => refused (target device is 4 GB); available RAM < 1.2 GB (process peak target) => skip this
  question; `PowerManager.getCurrentThermalStatus()` >= `THERMAL_STATUS_SEVERE` => skip; battery saver on, or battery < 15 % and not
  charging => skip. A skip is silent (old engine answers). Existing pattern: `PaymentVoiceActivity` already reads `isLowRamDevice`.
- Tests: fake clock timeout at 12 s; cancel flag stops the fake decode loop within one token; two questions in 50 ms => one runs;
  idle timer frees; each guard injected => zero model calls.

## 5. ANR safety and process isolation

- Nothing of the model on the main thread: file hashing, load, inference, unload, guard reads. The UI gets the result by a
  coroutine on the main dispatcher only. The ANR net already in the repo is extended, not copied: `AnrSafetyNetTest` (source check),
  `EveryScreenOpensTest` (StrictMode + 16 ms main-thread watchdog, instrumented), `scripts/anr_guards.py` and the ratchet
  `scripts/anr_ratchet.txt` (may only go down). New: the model settings screen and the assistant with a fake slow runtime are added to
  `EveryScreenOpensTest`; `PhoneBudgetRun` gets a model row.
- **Play vitals mapping**: an ANR in the model would appear as "Input dispatching timed out" on the assistant activity or a
  broadcast/service timeout; a native crash as a `SIGSEGV`/`SIGABRT` in `libllama.so`/`libonnxruntime.so`. Vitals are watched for 7
  days after each rollout step (s.12): user-perceived ANR rate must stay within +0.05 percentage points of the week before, and the
  model's native crash rate below 0.2 % of model users; above either => kill switch (s.1).
- **Process isolation: DO IT.** The runtime runs in a separate process (`android:process=":model"`, a bound service in the feature
  module) with a small AIDL/Messenger contract: in = normalised question text + allowed-meaning list, out = JSON string or an error
  code. Cost: about 15-30 MB extra RAM for a second app process (ESTIMATE, not measured), 50-150 ms first bind (ESTIMATE), one more
  manifest component, Binder limit 1 MB per transaction (our payload is < 4 KB). Gain: a native crash or OOM kills only `:model`,
  never the ledger; the kill-on-cancel backstop (s.4) becomes possible; memory is returned to the system completely on unload (process
  stops). The process holds no database handle and no prefs write access by contract (read-only by construction; checked by
  `scripts/check_hudhud_readonly.py` extended to the feature module's sources).
- Tests: fake runtime that `abort()`s => app survives, answer from old engine, crash counter +1; service death during inference =>
  fallback within 1 s; StrictMode clean on every model screen.

## 6. 16 KB pages, size record, ABI, desktop

- **16 KB**: the runtime `.so` files must have every LOAD segment `p_align >= 16384`. `scripts/check_16kb.py` already reads an AAB's
  `<module>/lib/` entries, so the feature module's libs are checked by the existing blocking step in `aab.yml` with no change; the
  build.yml step checks the universal test APK, which will NOT hold the feature module (note in the CI step). Build the runtime with
  NDK r28+ (16 KB default) or `-Wl,-z,max-page-size=16384` (UNVERIFIED for the exact NDK version: check the NDK page when coding).
- **Size record** (new `docs/model-size-record.tsv`, one row per build): file, ABI, bytes compressed in the bundle, bytes installed,
  SHA-256, runtime version/commit, model file, quantisation. Base app size is asserted unchanged (24.5 MB +- 0.3 MB; Play's own size
  report is the authority): a CI check fails if any `.so` of the runtime or any `.gguf`/`.onnx` appears in the base module.
- **ABI**: the feature module and AI pack are built for `arm64-v8a` only. A 32-bit-only phone never sees the setting (the row is
  hidden when `Build.SUPPORTED_64_BIT_ABIS` is empty). x86_64 only for the emulator test build, never shipped.
- **Desktop MSI**: the base MSI stays without runtime. The model pack for Windows = `llama.dll`/`ggml*.dll` (or
  `onnxruntime.dll`) + the model file, downloaded from the `model-pack` release (s.7) into the app's own data folder.
  `RuntimeSelfCheck` gets a `--model-self-check` probe run in `desktop.yml` on the downloaded test pack: the DLL loads, one fixed
  invented question returns valid JSON, unload frees memory. The jlink `modules(...)` list needs no new module if the binding is JNI
  (JNA would need nothing extra either; FFM is in java.base on JDK 22+). Risk: Windows Defender/SmartScreen may flag an unsigned
  downloaded DLL (UNVERIFIED); prefer the upstream release DLLs unchanged and record their hashes.

## 7. Download integrity

- **Phone (Play)**: Play delivers and verifies the feature module and AI pack (Play signing). We still check, before every load,
  the model file's SHA-256 against a **manifest compiled into the app** (`model_manifest.json` in the base module: model file name,
  bytes, SHA-256, licence id, manifest version). The hash is computed once after install (off the main thread, about 1-3 s for 400
  MB, ESTIMATE) and cached with the file's size and mtime; recomputed if either changes. Mismatch => refuse, delete, offer
  re-download (tamper refusal).
- **Desktop (GitHub Release `model-pack`, free, already the repo's host for `live.json`, `kmp-test`, `desktop-test`)**: a
  `manifest.json` + `manifest.sig` (Ed25519 signature; the public key is a constant in the app, the private key is a CI secret,
  never in the repo). Manifest lists every file: name, bytes, SHA-256, version, licence. The app verifies the signature, then each
  file's bytes and SHA-256 after download, before first load and at every app start (cheap check: size + cached hash). Any failure
  = refuse and delete. Resumable: HTTP `Range` requests into `<name>.part`, hash checked only on the whole file. JDK `Signature`
  "Ed25519" is in java.base (UNVERIFIED for the jlink image: add to `RuntimeSelfCheck`). GitHub's per-asset size limit was NOT
  checked (UNVERIFIED; 400-650 MB is expected to fit).
- **Before the owner agrees**: the screen shows the exact download size (phone: Play's `totalBytesToDownload` of the request;
  desktop: manifest bytes), the space it will take, Wi-Fi state, and the licence line. Buttons: "Download" / "Not now".
- **Wi-Fi only by default**: the request is made only on an unmetered network unless the owner ticks "use mobile data"; Play also
  asks for consent above 200 MB on non-Wi-Fi (W4). Disk check: free space >= 2 x download size, else a plain message.
- **Delete button**: phone: `deferredUninstall` of the module and the AI pack removal API (W5; removal is in the background) and the
  model is marked deleted at once (never loaded again even before Play frees the space); desktop: files deleted at once.
- Tests: flipped byte => refused; truncated `.part` resumes; bad signature => nothing downloaded beyond the manifest; disk full =>
  message, no partial file kept; manifest version below `model_min` => refused.

## 8. Privacy and data safety

- Nothing leaves the device: inference is local; the only network traffic is Play's own delivery (phone) or the GitHub GET of public
  files (desktop) carrying no user data (as `UpdateCheck` today). A unit test asserts zero sockets opened by the model path
  (extends the v1 gate "network call during a text answer = 0").
- No prompt/answer logging except the local shadow log of s.2 (text only on opt-in; clearable; excluded from backups).
- **Data safety form**: by W6 local-only processing is not "collection", so the answers do not change for the model. Add a new row
  to `docs/data-flows.tsv` (e.g. `F23-model-pack`: hosts Play / github.com, what is sent: nothing of the user's; default off) so the
  register stays complete. The owner's actual Console answers are not in the repository (UNSEEN, as F01).
- **Privacy policy**: extend s.11 "Voice entry and talking to the assistant" with a sub-part "Optional smart understanding download"
  (what is downloaded, from where, size, that questions never leave the phone, the local check log and its Clear button, how to delete),
  and s.24 "What the app sends over the internet" (desktop: a GET of public files from GitHub). Both English and Urdu pages.

## 9. Licensing and training-data constraint

- **Licences** (from Track C's `scripts/experiments/v2_bakeoff/MODELS.md`, checked there): Qwen3-0.6B Apache-2.0; llama.cpp MIT;
  DistilBERT multilingual Apache-2.0; ONNX Runtime MIT (NOT re-verified today). In-app: Settings > About > "Open-source licences"
  gets the model's full LICENSE text (Apache-2.0 s.4: give the licence, keep NOTICE files if any, state changes such as quantisation
  or fine-tuning) and the runtime's MIT text; the model card (`docs/hudhud-model-card-template.md`) names source repo, file, SHA-256,
  quantisation and who made it. A third-party re-pack (the 397 MB Q4_K_M) is NOT shipped: we quantise the official weights ourselves
  and record the command (BC-1502).
- **Anthropic Support ruling (2 Dec 2026, master plan s.5)**: a classifier trained on Claude-written text is allowed; an open model
  fine-tuned as an assistant on Claude-written outputs is NOT. So: Qwen route ships UNTRAINED (prompt + grammar only) or fine-tuned
  only on code-made, owner-written or openly licensed data; the encoder route (a classifier) may use the bank, which is 13,369 rows
  AI-written (Track B provenance sidecar). The release checklist re-reads the ruling and records the training data's provenance counts.

## 10. Play policy angle (summary of s.0)

- Device and Network Abuse (W1): runtime from Play only => feature module. Model file: not named by the policy (W2); shipped as an
  AI pack anyway. A CI check (new) fails the release AAB if any code path loads a `.so` from a writable path (`System.load(` with a
  files-dir path, `dlopen` of a downloaded file) outside the feature module's Play-installed split.
- The sideloaded test APK (GitHub `kmp-test`) is not distributed by Play: it may carry the runtime INSIDE the APK for the owner's tests
  (a separate `modelTest` flavour, never uploaded to Play), but never a code download (BC-1501).
- Not verified: any Play guidance specific to generative AI in apps (the "AI-Generated Content" policy) for a model whose output is
  never shown as generated text (ours is validated JSON mapped to fixed answers). To check before the first Play rollout (Q5).

## 11. Test plan

- **Unit (JVM, CI)**: validator (every meaning, span-not-in-text, figure-like output, wrong type, empty, oversized), fallback causes
  (s.3), guards (s.4), kill-switch keys (s.1), manifest/signature/hash (s.7), shadow log privacy (s.2), zero network (s.8), read-only
  source check (s.5).
- **On-device (instrumented, emulator x86_64 test build + the owner's phone)**: load, one inference, cancel, idle unload, background
  cancel, process kill, StrictMode on model screens.
- **Soak**: 500 invented questions in a row on a 4 GB phone, then 30 min idle, then 100 more: no OOM, no ANR, RSS back to baseline
  after unload, temperature status never above MODERATE.
- **Go/no-go table** (numbers; all must hold before each rollout step):

| Item | Limit | How |
|---|---|---|
| Gate G (all 8 conditions) | as master plan s.6 | laptop pack |
| Money-direction suite | 0 wrong on >= 200 cases | grown suite (s.6 of the plan) |
| p95 latency (4 GB phone) | <= 8 s; hard stop 12 s | soak log |
| Process peak RSS (`:model`) | <= 1.2 GB | soak log |
| Base app size | unchanged, 24.5 MB +- 0.3 MB | Play size report + CI check |
| Model + runtime download | <= about 0.5 GB compressed | size record |
| 16 KB | all LOAD p_align >= 16384 | `check_16kb.py` on the AAB |
| ANR / crash (vitals, 7 days) | ANR +<= 0.05 pp; model native crash < 0.2 % of model users | Play vitals |
| Invalid output unhandled | 0 | unit + soak |
| Network calls during an answer | 0 | unit |
| Shadow promotion | s.2 numbers | on-device summary |

## 12. Phased rollout (each step needs the owner's separate yes; APK, AAB and MSI each need their own yes)

| Step | Who | Gate to enter | Owner approves |
|---|---|---|---|
| 0 | nobody (code merged, `MODEL_ROUTE=none` in release) | gate G GO | the integration of the winning route |
| 1 | Play internal testing (owner + named testers) | unit + on-device tests green, go/no-go rows 2-8 | the AAB upload to internal testing |
| 2 | owner only, shadow, 7+ days | step 1 installs work, download/delete tested | turning shadow on on his phone |
| 3 | owner only, model answers | s.2 promotion numbers | his "use it" tap |
| 4 | production, staged 5 %, switch still default OFF | 7 days vitals clean at step 3 | production release at 5 % |
| 5 | 100 % (still opt-in per device) | 7 days vitals clean at 5 % | full rollout |
| D | desktop MSI with model pack | the same numbers on the laptop | the MSI and the `model-pack` release |

Kill switch `"model": false` is the immediate stop at any step; a halted rollout in Play Console is the second.
Risk R1: AI packs are beta and the delivery library alpha (W3, W4); if Google changes or withdraws them, step 1 stops and the fallback
is a model hosted on our GitHub release (allowed by the policy text, W2) with the s.7 desktop integrity scheme, runtime still in
the Play feature module.

## 13. Open questions for the owner (decision-ready)

1. **Delivery route**: phone runtime as a Play feature module and model as a Play AI pack (free, Play-signed), instead of our own
   download for both. Recommendation: YES (the runtime cannot legally come from elsewhere; the model could, but one path is safer).
2. **How you test it**: the real download path works only for an app installed from Play, so your tests go through Play internal
   testing (or internal app sharing), not the kmp-test link; the kmp-test link may get a bigger test-only build with the model inside.
   Recommendation: YES to internal testing for this feature only; kmp-test stays as it is for everything else.
3. **Separate process for the model** (+ about 15-30 MB RAM, ESTIMATE): a model crash can never close the khata. Recommendation: YES.
4. **Local check log**: keep only counts by default, and the question text only if you tick "keep my questions"? Recommendation:
   counts only by default; text opt-in, clearable, never backed up.
5. **Minimum phone**: hide the option below 3 GB RAM and on 32-bit phones, arm64 only. Recommendation: YES (the 4 GB target of the plan;
   smaller phones would fall back almost every time).

**Owner decision, 19 Dec 2026 07:05 (Karachi):** YES to all five recommendations above, with the minimum phone fixed at 3 GB RAM and
arm64 only. The old Hudhud (rules + sense.bin) keeps running on every phone, the model is only an optional download. The 3 GB line and
every number in this design (8 s, 1.2 GB peak) stay TARGETS until measured on real phones. Nothing here is a yes to a push, an APK, an
MSI or a Play Console change; each of those still needs his own separate yes.

## 14. Already reusable in the repo

- `shared/.../data/LiveControl.kt` (kill switch file, 6 h cache, 8 s deadline, 16 KB cap, last-known on no answer) + `LiveControlFetchTest`.
- `desktop/.../UpdateCheck.kt` (GitHub release public-file GET, no user data) and the release-tag hosting pattern (`live-control`,
  `kmp-test`, `desktop-test`).
- `desktop/.../RuntimeSelfCheck.kt` + `desktop.yml` packaged-runtime check; `desktop/build.gradle.kts` `modules(...)`.
- `scripts/check_16kb.py` (already reads `<module>/lib/` in an AAB) and its blocking step in `aab.yml`.
- ANR net: `AnrSafetyNetTest`, `EveryScreenOpensTest`, `StrictModeWatchTest`, `scripts/anr_guards.py`, `scripts/anr_ratchet.txt`,
  `PhoneBudgetRun`.
- `scripts/check_hudhud_readonly.py` (no-write gate), v1 hard-zero gates, `docs/hudhud-model-card-template.md`.
- `BackupCodec` (to prove the shadow log is excluded), `docs/data-flows.tsv` (data-flow register with Data safety columns),
  `docs/privacy-policy.html` / `-ur.html` sections 11 and 24.
- Track C pack `scripts/experiments/v2_bakeoff/` (download log with SHA-256, `MODELS.md` licences and sizes, gate printout).
- WorkManager is NOT reused for the model (s.4: no background inference).

## 15. Facts: verified vs not

Verified on official pages 19 Dec 2026: W1-W6 above. Taken from Track C's checked file (not re-checked today): Qwen3 official GGUF
only Q8_0 639 MB; third-party Q4_K_M 397 MB; Apache-2.0 / MIT licences. NOT verified: that a GGUF outside Play is allowed (our
reading of W2); exact NDK version for 16 KB default; GitHub per-asset size limit; Ed25519 in the jlink image; SmartScreen/Defender
behaviour for a downloaded DLL; ONNX Runtime licence today; extra RAM and bind time of a second process; hash time for 400 MB;
any Play generative-AI policy angle; all device numbers (p95, peak RSS) are targets, not measurements.
