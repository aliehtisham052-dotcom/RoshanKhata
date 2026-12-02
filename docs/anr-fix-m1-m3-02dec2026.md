# Roshan Khata: the fix of the two medium ANR risks M1 and M3 (2 Dec 2026, branch kmp-desktop-16)

Follows `docs/anr-audit-02dec2026.md` (M1, M3) and the pattern of `docs/anr-fix-c1-c2-02dec2026.md` (work off the main
thread, the answer shown on main, a stale answer never shown, lifecycle-bound). **The Android, Robolectric, instrumented
and Windows code here was not compiled**: there is no Android Gradle build in this environment, so CI's build is the
first compile. The two new plain-Kotlin classes and four JVM test classes were compiled and run here with Gradle's own
Kotlin compiler (lesson 93); every check of `strings.yml` passes (37 of 37).

## M1. Text-to-speech on the main thread

### What was found (read in the code)

- `ui/HudhudVoice.kt`: documented "Main thread only". Every spoken answer called `plan()` -> `offlineVoices` ->
  `t.voices` (the engine's whole voice list) and `speak()` -> `t.setVoice` each time; `t.speak`, `t.stop`,
  `t.shutdown`, `t.defaultEngine` also ran on main (the sheet's say, the voice settings sheet).
- `PaymentVoice.kt` `PaymentSpeaker`: called from `PaymentListenerService`'s `Main.immediate` scope; `t.voices`,
  `t.setVoice`, `t.speak`, `t.stop`/`shutdown` and the chime (`RingtoneManager.getRingtone(...).play()`, which looks the
  sound up and prepares a player) on main.

### Root cause

Each of those is a binder call into another process (the speech engine's, the media server's). While the engine's
process starts or loads a voice the call waits, seconds on a low-end phone. The classes were written as main-thread
state machines and called the engine inline because the calls look like plain getters and setters.

### The fix

- `ui/SpeechLine.kt` (new, plain Kotlin): one daemon thread per speech class. `run(work)` and `ask(otherwise, work,
  answer)`; the answer comes back on main; a call that throws answers `otherwise` and the line goes on. One thread, so
  the engine hears its calls in the order given (a stop given before a speak reaches it first, as on main).
- `HudhudVoice` (`LINE`, `:552`): every engine call is now in the line's work — `planOn` (`:273`, the voice list and
  the choice), `speak` (`:294`: setVoice + pace + pitch on the line, the answer through `voiceSet` `:325`), `play`
  (`:407`: the parts spoken on the line, the answer through `taken` `:431`), `stopNow`/`failedTry` (stop), `shutdown`
  (`:481`, stop + shutdown after what was given before), `voices` (`:497`), `engine` (`:514`), the voice picked by name
  in `speak(textIn)`. State stays on main. Stale answers are dropped: `engineTurn` moves on at every `shutdown` (plan,
  voices, engine and the named voice compare it); `turn` moves on at every stop and shutdown (`voiceSet` uses the voice
  only while its answer is still the one being said); `taken` acts only for the try still being said. A listener is the
  current one from the moment `speak` is called, so a stop or a new answer before the engine took the voice ends it with
  `onDone` exactly once, as before.
- `PaymentSpeaker` (`LINE`, `:729`): `announce` (`:672`) writes the words on main as before, then on the line: the
  voice, setVoice, speak — or the chime when no voice is usable; `chime` (`:705`) goes to the line (`ring`, `:710`);
  `checkUrdu` (`:662`) asks the line; `shutdown` (`:717`) moves `engineTurn` (`@Volatile`, read on the line) so words
  for an engine let go are dropped, not chimed (as `waiting.clear()` always did).
- `engineMaker` (both, `@VisibleForTesting`): the one place an engine is made, so a test can put in a slow one.
- `scripts/check_main_thread.py` gained `speech_on_line`: in the files of `SPEECH`, every engine call must sit in the
  work of `LINE.run { }` or inside the brackets of `LINE.ask( )` (its answer, after them, runs on main) or in a listed
  helper, and helper calls likewise; any other file that makes a TextToSpeech or gets a ringtone is refused. Its
  self-test `scripts/test_check_main_thread.py` (in strings.yml's step) plants 8 faults in a copy and catches each.

Same results as before: the same voice chosen (the same filter, `HudhudPrefs.voiceName`), the same words, setVoice before
every answer, the same retry and start watch, the same listener calls. The voice list is NOT cached (the audit's
suggestion): a voice downloaded while the sheet is open is still found at the next answer, as before; the list is read
on the line instead.

## M3. Whole-list filter and format per keystroke on the main thread

### What was found

- `PartyDetailActivity.renderEntries`: each search (after the 180 ms pause), day range or order filtered every line,
  built a search text per line (`Format.money`, unit words, every goods line) and sorted, on main; the collector worked
  out every line's running balance and sorted each entry's goods on main at each change of the book.
- `CounterSaleActivity.showRecent` and (same class, found here) `showReturns`: at each key, `SaleSearch.matching` over 60
  days of tickets and a line per ticket (`Format.money`, `getString`) on main, the first list before the dialog showed.
- Windows `KhataCustomer.kt` `CustomerPane` (the same class on the other platform): the filter (`entryMatches`, which
  formats each amount) and the grouping by day ran in `remember` on the thread that draws at each key.

### Root cause

The lists were built for small books; the work grew with the book inside a TextWatcher or a collector on the main
thread, and `BigBookPerfTest` timed only the Khata list's keystroke.

### The fix

- `ui/LatestRender.kt` (new, plain Kotlin + coroutines): `show(pause, compute, shown)` cancels the job before it, takes
  a generation number, waits `pause`, runs `compute` on `Dispatchers.Default`, and shows only if its number is still
  the newest; `cancel()`. The scope is the screen's `lifecycleScope`: nothing is shown after the screen is gone.
- `PartyDetailActivity`: `renderEntries` (`:3053`) reads the box, days, order and rows on main and hands
  `arrangeEntries` (`:3062`, reads only its arguments) to `entryRender` (`:374`); `showEntries` (`:3102`) submits,
  trims the selection and sets the empty text on main, from the rows the search was made of, not once the screen is
  finishing. The collector runs `ledgerRows` (`:761`) on `Dispatchers.Default` (`collectLatest` still drops a reading a
  newer one replaced). The existing 180 ms pause is kept.
- `CounterSaleActivity`: `ticketLines`/`returnLines` (`:556`, `:567`) find and write the lines off main with the
  screen's words read on main first (`pos_walk_in`, `pos_status_void`); the first list is made on Default before the
  dialog is built; typing goes through `searchAsTyped` (`:581`) -> `LatestRender` with a 180 ms pause
  (`SEARCH_PAUSE_MS`, the customer screen's); closing the dialog cancels a search in flight; `shown` and the adapter are
  set together on main, so a tap still opens the ticket it shows.
- Windows `CustomerPane`: `produceState<LedgerShown?>` keyed by `party.id` runs `ledgerShown` (`:550`, the old filter
  and order plus the grouping by day) on `Dispatchers.Default`; null until the first answer for an account (the room is
  kept, nothing is said, no tick is trimmed), so one account's rows never show under another's head.

Same results, same order, same strings; no new user-visible string.

## Tests

Run here (Gradle's own Kotlin compiler, `/home/claude/work/anr-m/run.sh`): **OK (20 tests)**.

- `app/src/test/.../ui/SpeechLineTest.kt` (4): a 2 s voice list asked from the "main" thread returns in < 100 ms and
  the answer comes on main; a slow `run` does not hold the caller; calls reach the engine in the order given; a call that
  throws answers its stand-in and the line goes on.
- `app/src/test/.../ui/LatestRenderTest.kt` (6): work off the main thread, answer on it; an older slow search never
  lands on a newer one; a closed list shows nothing; keys 40 ms apart with a 150 ms pause compute once; nothing after
  the scope is gone; answers in order.
- `app/src/test/.../SpeechOffMainTest.kt` (5, source): every engine call of both classes in the line's work or a
  helper the line alone calls; the stale-answer checks (`engineTurn`, `turn`, `current`); one place the engine is made.
- `app/src/test/.../ListSearchOffMainTest.kt` (5, source): the customer screen, its collector, the counter's two lists
  and the Windows page use the off-main paths; the off-main functions touch no view, string or field; LatestRender's
  cancel, generation check and Default.
- CI only: `app/src/test/.../ui/HudhudVoiceSlowEngineTest.kt` (Robolectric, 4): an engine whose voice list and setVoice
  each take 1.5 s; plan and speak never hold the main looper 500 ms and come to the phone's voice and one spoken answer;
  a stop before the voice was taken ends the answer once and nothing is spoken; a shutdown mid-question gives no answer;
  the payment voice speaks (voices, setVoice, speak) without holding main.
- CI only: `BigBookPerfTest.customerSearchLeavesTheMainThreadFree` (on-device): a main-thread watchdog (post every
  16 ms) while the 5,000-line customer is searched ("1", "50", "rk-0", "qqzzqq", three runs each, the shortest stall
  counted), budget 150 ms; a query nothing holds empties the list and a blank one shows every line again.
- CI only: `desktop/src/test/.../LedgerShownTest.kt` (2): `ledgerShown` keeps exactly the old rows and order for 6
  searches x 2 orders x 2 windows; the days hold the rows in order.
- `python3 -I scripts/test_check_main_thread.py`: 8 planted faults caught; a comment, the real tree and a clean copy pass.

**Planted bugs (`/home/claude/work/anr-m/mutate.py`, log `mutants.log`): 21 run, 21 killed.** Hudhud plan on main;
Hudhud stop on main; plan answer for a let-go engine kept; stale voiceSet kept; old try's words acted on; stop not moving
the turn; payment chime on main; payment voice set/speak on main; payment words for a let-go engine kept; SpeechLine.ask
on the caller; SpeechLine.run on the caller; SpeechLine on two threads; LatestRender work on main; stale job not
cancelled; generation check removed; pause removed; customer search on main; ledger balances on main; counter search on
main; counter search not cancelled on close; Windows filter on the drawing thread. One first planted form of
"SpeechLine.ask on the caller" (`run {` inside `ask`) was an equivalent mutant (it resolved to SpeechLine's own `run`,
still on the worker); replaced by `kotlin.run {`, and `run` on the caller got its own test, which then killed it.
Honest: the generation-check mutant is killed only by the source check (with the job cancelled on the same thread,
`withContext`'s prompt cancellation already drops the old answer; the number is the second guard).

## Honest limits

- The engine is still made on main (`TextToSpeech(app, listener)`: a bind to its service and a package query to the
  system, not a wait on the engine's process). Moving it would need the init answer and the field to meet on main; left.
- `forVoice` (the answer's words for the voice) still runs on main: one answer's text, small.
- The counter's ArrayAdapter still takes every line on main (`addAll`, a list add; ListView draws only what is seen).
- The phone's customer search does not read Urdu/Persian digits as 0-9 (Windows' `entryMatches` does). Not changed
  here: the brief was "same results"; a candidate for its own fix.
- Windows' `after` (balance per line) and `goodsOf` maps are still worked out on the drawing thread when the entries
  change (not per key); a candidate for the same treatment.
- The on-device budget (150 ms) is an emulator's; GC pauses are filtered by the shortest of three runs, not removed.

## What CI must prove

1. The app, its unit tests, its instrumented tests and the desktop module compile (first compile of `HudhudVoice.kt`,
   `PaymentVoice.kt`, `PartyDetailActivity.kt`, `CounterSaleActivity.kt`, `KhataCustomer.kt`, `HudhudVoiceSlowEngineTest`,
   `BigBookPerfTest`, `LedgerShownTest`).
2. `SpeechLineTest`, `LatestRenderTest`, `SpeechOffMainTest`, `ListSearchOffMainTest`, `HudhudVoiceSlowEngineTest` (4:
   in particular that Robolectric lets the TextToSpeech subclass override `getVoices`/`setVoice`/`speak`), and
   `LedgerShownTest` pass; read each class's own line.
3. `BigBookPerfTest.customerSearchLeavesTheMainThreadFree` passes and its annotation gives the stall per query;
   `customerScreenOpensInsideBudget` and `aSavedEntryReachesTheCustomerScreen` still pass (the list now arrives through
   LatestRender). `ScreenProofTest`'s Khata proofs still show the account's entries (the list now arrives one frame later).
4. Not provable by CI, to try on the owner's phone: Hudhud speaking an answer the first time after a phone restart (the
   engine starting), Stop while he speaks, the payment voice on a payment notice, the voice settings' samples; the
   customer search and the counter's Recent sales search on a big book.
