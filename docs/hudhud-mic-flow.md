# Hudhud's microphone: when it opens and when it closes

**8 Dec 2026, the voice conversation** (the owner on the APK of e73c382: "it doesn't cover up", he cannot tell when it
listens; "like ChatGPT/Claude voice mode"). What changed from the 7 Dec flow below is in the next section; the research
and sources are `docs/hudhud-voice-mode-research.md`; the rules are `shared/.../data/HudhudVoiceMode.kt`
(`HudhudVoiceModeTest`, with a simulator of a scripted owner against early-ending recognisers) and the phone's glue is held
by `HudhudVoiceSheetSourceTest`.

## The voice conversation (8 Dec 2026)

**Why the 7 Dec build still felt strange** (review of e73c382; file:line as they were):
1. One tap was one recogniser session (`HudhudListen.SILENT_RESTARTS = 0`, HudhudListen.kt:64): a recogniser that gave up
   after 2–5 s of silence ended the listening long before the owner's 10 s, and the sheet said "I'll wait here".
2. The recogniser still ended the sentence: only words that plainly go on ("Bilal ko", an amount) were carried on, once
   (`carryOn`, `CARRIES = 1`); "Bilal ka hisaab … aur Ali ka" was answered half-way on a recogniser that cut at the pause.
3. A carried session restarted the quiet clock (`carry` set `changedAt = t`, HudhudEars.kt:528) and the time the new
   session needed to start counted as silence.
4. The look flickered: the status line was written in 14 places (`setState`), blanked by `settle()` between his voice and
   the next listening (HudhudSheet.kt:1288) and set to "listening" before the microphone was open (HudhudSheet.kt:640); the
   round button popped Stop→Mic→Stop every turn (`micAtRest` + `syncAction`'s scale pop, HudhudSheet.kt:654, :1547), and
   the bird flicked glad→listening.
5. Beeps: the "ready" bird call played before EVERY listening, the conversation's re-opens included
   (HudhudSheet.kt:645), on top of the phone recogniser's own sound.
6. Speaking showed the Mic button; a tap then started a new conversation with no word for what it did.
7. The turn limit (`MAX_TURNS`) ended the conversation silently.
8. Nothing held the phone's audio focus: another app's music played over his voice and into the microphone.

**The decided flow:**
- **One tap = one conversation; one turn = one sentence, however many recogniser sessions it takes.** A session the
  recogniser ended by itself is opened again at once (150 ms) while the turn is open — `HudhudVoiceMode.afterSessionEnd`:
  words that go on; a sentence not plainly complete (`endsComplete`) whose silence so far is under the quiet wait; or
  silence (at most `SILENT_RESTARTS` = 2 a turn, only after a session that listened at least 1.0 s counted from ready, never
  with under 1.5 s of the 10 s left). The quiet wait (`HudhudVoiceMode.quietFor`, also the watch's): 1.2 s after a plainly
  complete sentence, 2.5 s after a joining word or an amount, 2.2 s after anything else. The sheet is told "listening" once and gets one outcome (the table's `LISTENING + CARRY`/`HEARING + CARRY`).
  A session ended on a complete sentence ("… batao", "… diye", "…?") is answered at once. At most 3 re-opens after words.
- **Only listened time is silence**: a session opened again continues the quiet clock from what was really heard
  (`resumeQuiet`), and the watch holds while it is not yet ready (`deafPause`, up to `READY_WAIT_MS`). A word said in the
  ~0.3–0.6 s the new session takes to start can still be lost (the simulator shows it; Android 13+'s segmented session has
  no such gap).
- **Android 13+ with the phone's own recogniser asks for a segmented session** (`EXTRA_SEGMENTED_SESSION` =
  `EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS`, 30 s): one session the whole turn; pieces through `onSegmentResults`, joined;
  Hudhud's watch stops it. One that ignores the ask behaves as above.
- **Errors, one rule on every phone** (`afterError`): 6/7 are the recogniser ending by itself; 5 (client) too once words
  came or on a re-opened session; 8 (busy) and 11 (disconnected) on a re-opened session make a fresh recogniser once
  (`freshAgain`, 500 ms); anything after Hudhud or the owner asked for the words ends the turn with what was heard; the
  rest are faults, said as before.
- **The look** (`HudhudVoiceMode.phase` → `Shown`): IDLE / LISTENING / THINKING / SPEAKING, held steady — a new look must
  hold 250 ms and a shown look stays 600 ms; the owner's tap, and idle after a conversation ended, show at once. The breath
  between his voice and the next listening is LISTENING (never idle). One writer: `HudhudSheet.refresh()`. Shown as: the
  halo around the round button (`HudhudVoiceRing`: green swelling with his voice and a slow ring while listening, dimmer
  until the microphone is really open; a turning gold arc while thinking; green waves while speaking; nothing idle; still
  drawings with the phone's animations off), the status under his name (`hudhud_listening` / `_thinking` / `_speaking`)
  with the hint after it on the same line, in a quieter colour (`hudhud_vm_tap_stop`: "Tap to stop", `hudhud_vm_tap_talk`:
  "Tap to talk"; one line always, so the header never moves). While he thinks there is no hint and the button rests dimmed.
- **A tap means what he saw** (`HudhudVoiceMode.tap`): listening → FINISH (the conversation ends; words heard are answered);
  speaking → BARGE_IN (his voice stops, the microphone opens after `AFTER_SPEECH_MS`); thinking → KEEP (the question is never
  thrown away); idle → START; the microphone already open behind an older look → KEEP. The round button shows Stop (gold ring, `state_activated`) only while the look
  is listening, sinks a little when pressed (`animator/hudhud_mic_press`), its picture cross-fades.
- **Sound**: the "ready" bird call only on the owner's own tap (`readyCall`); no volume is ever muted.
- **Audio focus** (`HudhudFocus`): `AUDIOFOCUS_GAIN_TRANSIENT`, assistant/speech, only with the app in front and while the
  conversation lasts, he listens or he speaks; let go otherwise and when the sheet closes.
- **The background** (`HudhudSheet.lifeWatch`): the app going to the background ends the conversation (`CONVERSATION_END 4`),
  lets the microphone go (words said so far are still answered; `CANCEL 5` before it opened) and gives the focus back; an
  answer waiting for the screen to come back is not "speaking"; the halo stops with the window.
- **Errors in a session he did not ask for** (re-opened within the turn, or the conversation's own listening after an answer)
  with nothing heard end calmly as nothing heard, whatever the code — never a trouble card or the voice-search box.
- **One end, one re-open**: a second end callback of the same session (onResults then onError) is ignored while the re-open
  is posted (`rearming`); a fresh recogniser's delayed start is taken away by `cancel()` and checks the turn (`turnId`).
- **The turn limit** (`MAX_TURNS` 12) says "I'll wait here — tap the microphone…" on the card.

**Words on the screen always get an answer** (the owner, 8 Dec 2026: "the mic hears, the words are written on top, but no
result follows"; the engine answers "Asghar Ali ka khata" right on a clean copy, so the break was on the phone's path). Every
path where heard words could end without a card, and its fix:
- a fault after words (network, server, audio, a missing language pack, too many requests) was said as a fault card or
  opened the voice-search box: now the words are the question (`afterError` → WORDS; `failed()` and `nothing()` ask
  `wordsWin` first; WORDS_KEPT in the report);
- a turn's words could survive into the next turn's outcome (heardSoFar was cleared only when a recogniser opened):
  `HudhudEars.start` clears them;
- a tap of impatience while he worked out the answer (shown as "thinking") cancelled the answer job: now KEEP;
- an answer job cancelled or never finishing left no trace: every stop names who (`stopJob`, ANSWER_LOST); a question
  still without its card after `ANSWER_WAIT_MS` (8 s) gets a "looking in your book…" note (ANSWER_SLOW) — the answer is never
  cancelled for being slow and clears the note when it comes; only a real failure of the read shows the failure card;
- a tap within the look's settle time after a typed question or a chip read as START and cancelled it: an answer being
  worked out now keeps its question whatever the look shows;
- a stop tapped between two recognisers of one turn did nothing (`stop()` needed a recogniser): the words are the question;
- a recogniser made anew that could not start ended as a fault: the words are the question.

**New in the mic report** (60 rows now): `QUESTION` (1 spoken, 0 typed or a chip), `ANSWER` (the kind of answer, named:
PARTIES, PERSON, UNKNOWN, ERROR, …; `HudhudVoiceMode.AskKind`), `ANSWER_COUNT` (how many it matched, a count — never
who), `ANSWER_LOST` (0 a new question, 1 a tap, 2 the sheet closed, 3 other), `ANSWER_SLOW` (seconds; a note, nothing cancelled), `WORDS_KEPT` (the error or trouble
number whose words were answered instead), `CANCEL` now with why (0 a new listening, 1 typed, 2 a new question, 3 the owner's
stop before the microphone opened, 4 the sheet closed, 5 the app went to the background), `REARM_SILENT` (count), `SEGMENT` (count), `SEGMENT_END`, `FRESH` (the error),
`SHOWN` (0 idle, 1 listening, 2 thinking, 3 speaking), `TAP_AS` (0 start, 1 finish, 2 barge-in, 3 keep), `FOCUS` (1 held,
0 let go, 2 refused), `CONVERSATION_END` (0 the owner, 1 silence, 2 a fault, 3 the turn limit, 4 not re-opened);
`MIC_START` code 3 = a segmented session on the phone, 4 = a fresh recogniser. One copy of the report shows where a turn broke: `HEARD` then `QUESTION 1` then `ANSWER n NAME` is a turn that reached its
card; `HEARD` without `QUESTION` would be the sheet dropping it; `QUESTION` without `ANSWER` has an `ANSWER_LOST` saying who.
How to read a good conversation: one `TAP`,
`TAP_AS 0`, `SHOWN 1`, `MIC_START`, `READY`, words, (`CARRY_ON`/`REARM_SILENT` + `MIC_START 2` without any `SHOWN` between),
`HEARD`, `SHOWN 3` (or `2` then `3`), `SPEAK_END`, `SHOWN 1`, `REOPEN` … — a `SHOWN` line between two `MIC_START`s of one
turn would be the flicker this fixed.

The 7 Dec flow below still holds except where the section above says otherwise (rule 1 of "The decided flow" and the
"one recogniser session" wording: a turn may now take up to three sessions, invisibly).

Written 7 Dec 2026 after the owner's report from his phone (APK 5431303): "the microphone switches on and off 3-4 times
within about 5 seconds". The rules are pure and tested in `shared/.../data/HudhudListen.kt`
(`HudhudListenTest`, `HudhudMicFlowTest`); the phone follows them in `app/.../ui/HudhudEars.kt` (the recogniser) and
`app/.../ui/HudhudSheet.kt` (the sheet and the conversation). The Windows panel (`desktop/.../HudhudPane.kt`) has no
microphone and does not use any of this.

## What caused the switching

1. **Silent restarts (4 Dec 2026, BC-743).** A recogniser that ended by itself with nothing heard was started again up
   to twice (`SILENT_RESTARTS = 2`). Each start is a new `SpeechRecognizer` session: the phone shows its mic-in-use mark
   and may play its own earcon each time. Google's recogniser often gives up on silence after 1.5 to 3 s, so one tap
   showed the microphone three times in about five seconds.
2. **A stop taken for the end of speech.** `HudhudVoice.stop()` tells its listener `onDone()`. The sheet's `onDone`
   called `settle()`, and `settle()` always called `listenSoon()` while a conversation lasted. So any stop of his voice
   (a new question arriving, a tap while he spoke, the voice switch) scheduled a mic re-open 450 ms later. A quick
   answer could then be spoken while the microphone opened. This was already in APK d754991, which had no silent
   restarts but still showed the problem.
3. **Answers not said aloud re-opened the microphone.** A choice, a guess, an answer with the balance hidden, or a phone
   with no voice: `settle()` re-opened the microphone 450 ms after the card, with nothing said in between.
4. **No minimum gap.** Nothing stopped two sessions from opening a fraction of a second apart.

## The decided flow

1. **One tap = one listening = one recogniser session.** `SILENT_RESTARTS = 0`. Nothing heard ends calmly: one written
   line (`hudhud_conversation_wait`), nothing said aloud, the microphone closed. He taps again.
2. **At most one carry-on**, only when words were heard and the sentence is plainly unfinished (`carryOn`: "Bilal ko",
   "... paanch sau"). For the owner it is the same listening: no second "listening", no second ready call. The
   recogniser itself restarts 150 ms later (`RESTART_GAP_MS`), so the phone's own mic mark may blink once. That is the
   only exception to "one session".
3. **The conversation re-opens the microphone only after his spoken answer FINISHED by itself**, at most once per answer,
   never after silence, a fault or "not understood", never with the sheet closed or the app in the background, never
   while he speaks or something is worked out or typed (`HudhudListen.reopen`). The wait is
   `reopenDelay = max(LISTEN_AGAIN_MS 450, what is left of MIN_GAP_MS)`, and the rule is asked again when the wait is
   over. Any refusal ends the conversation.
4. **No two sessions are closer than `MIN_GAP_MS` (600 ms)**, whoever asks: `HudhudEars.start` waits
   `gapWait(now, lastClosedAt)` (and the ready call's length, whichever is longer).
5. **A tap while he speaks** stops his voice first and the microphone waits `AFTER_SPEECH_MS` (300 ms), so his last
   syllable is not heard as the owner's first word.

## States and events (`HudhudListen.next`)

States: `IDLE`, `ARMING` (the ready call or the gap, the phone's language check, the "go online?" question),
`LISTENING` (the recogniser is ready for speech), `HEARING` (words came), `CLOSING` (Hudhud's watch or the owner's stop
asked the recogniser for its words), `DONE` (one outcome given). `DONE` behaves as `IDLE` for the next tap.

| state \ event | ARM | OPENED | WORDS | CARRY | CLOSE | HEARD | NOTHING | FAILED | CANCEL |
|---|---|---|---|---|---|---|---|---|---|
| IDLE | ARMING | - | - | - | - | - | - | - | - |
| ARMING | - | LISTENING | HEARING (4) | - | - | DONE (4) | DONE | DONE | DONE |
| LISTENING | - | - | HEARING | LISTENING (5) | CLOSING | DONE | DONE | DONE | DONE |
| HEARING | - | - (1) | HEARING | HEARING | CLOSING | DONE | - (2) | DONE | DONE |
| CLOSING | - | - | CLOSING | - (3) | - | DONE | DONE | DONE | DONE |
| DONE | ARMING | - | - | - | - | - | - | - | - |

`-` means not allowed: the event is ignored and noted in the mic report as `IGNORED` with the event's number (below).
(1) The carry-on's new recogniser session reports ready again; ignored, so the sheet is not told "listening" twice.
(2) Words were heard, so the listening cannot end as "nothing heard".
(3) A microphone Hudhud or the owner closed never carries on.
(5) 8 Dec 2026: a silent session the recogniser ended, opened again within the turn — the same listening.
(4) A recogniser may send words, or its final words, before it says it is ready (review of 85cd8d2, BC-790): the microphone was
open after all. Before, ARMING ignored them and the sheet kept a Stop button over words that were thrown away. Words before ready
also start Hudhud's watch (no ready call came to start it).

A refused `OPENED` while the microphone is open (LISTENING, HEARING, CLOSING: the carry-on's second session, a ready said twice,
a late ready after the words) is expected and is NOT written to the mic report (`HudhudListen.reportIgnored`, BC-793); every
other refused event is still written as `IGNORED`.

After `startListening` the ears wait at most `READY_WAIT_MS` (6 s) for the recogniser's first sign (ready, words or a fault);
still `ARMING` then, the recogniser is let go and the listening ends as a fault (`OTHER`, noted `NO_READY`; BC-791). The wait is
taken away on every way out (ready, words, an outcome, `drop`, `cancel`, `destroy`).
Every outcome (`HEARD`, `NOTHING`, `FAILED`) leads to `DONE`, and `DONE` takes no outcome, so one listening gives the
sheet exactly one `onHeard` or `onTrouble`.

## Who may open or close the microphone

| Code path | What it does | Guard |
|---|---|---|
| `HudhudSheet.listen()` (the round button, and `start(listenNow)` when the sheet opens from a microphone) | taps: notes `TAP`; if listening, `ears.stop()` (open) or `ears.cancel()` (arming); else stops his voice (`hush`) and `hearMyself(afterSpeech)` | a second tap is always "that is all": it ends the conversation |
| `HudhudSheet.askForMic()` granted | `hearMyself()` | Android's permission answer, once |
| `HudhudSheet.listenSoon(a)` from `settle(spokenToEnd = a)` | `hearMyself(again = true)` after `reopenDelay` | `HudhudListen.reopen` before the wait and again after it |
| `HudhudSheet.hearMyself()` | ready call (when bird calls are on), then `ears.start(tag, wait, again)` | the only caller of `ears.start` |
| `HudhudEars.start()` | `cancel()`, `ARM`, waits `max(lead, gapWait)`, then `begin()` | `MIN_GAP_MS`; the wait is dropped if the state left `ARMING` |
| `HudhudEars.listen()` | `startListening` (`MIC_START` code 0 online, 1 on the phone) | only from `ARMING` (via `begin`, `startChecked`, the online question's yes) |
| `HudhudEars.again()` | `startListening` once more for the same turn (`MIC_START` code 2) | `turnGoesOn` (`HudhudVoiceMode.afterSessionEnd`) and `step(CARRY)`; skipped if closed or cancelled meanwhile |
| `HudhudEars.freshAgain()` | a new recogniser for the same turn after "busy"/"disconnected" (`MIC_START` code 4) | `HudhudVoiceMode.afterError` → FRESH, once a turn; skipped if the turn ended meanwhile |
| `HudhudEars` watch: `Step.CLOSE` | `stopListening` (`CLOSE_QUIET` / `CLOSE_LONGEST`) | `step(CLOSE)` |
| `HudhudEars.stop()` (owner's stop) | `stopListening` (`STOP_TAP`) | `step(CLOSE)`; nothing if no recogniser |
| `HudhudEars.cancel()` / `destroy()` | releases the recogniser, no outcome told | from the sheet: typing, an answer starting, the sheet closing |
| `HudhudVoiceSheet` | its own `HudhudEars` only asks the phone about packs (`status`, `downloadPack`); never `start` | - |

What ends the conversation (`endConversation()`): silence or any trouble (`onTrouble`), typing, a chip, a typed send,
"bas"/"chup"/"khuda hafiz" and voice-off words, the Stop chip, a tap while he listens, a change of look, the sheet
closing, any rest of his that was not his spoken answer ending by itself (`settle` without `spokenToEnd`), and any
refusal of `reopen`.

How "his answer ended by itself" is told apart from a stop: every stop the sheet makes goes through `hush()`, which sets
`hushing` around `voice.stop()`; `onDone` counts only when `!hushing` and the answer is still the one on the card.
Not covered: the speech engine's own `onStop(interrupted)` (another app taking the audio) also reaches `onDone` without
a sheet stop; `HudhudVoice` cannot tell it apart today, so that rare case may still re-open once (after the gap).

## The mic report

Hudhud's settings (the sheet's gear, or More → Hudhud's settings; in the app from Google Play the row is **Mic report** itself) → **Tools** (the folded row at the foot) → **Mic report**.
A dialog shows what it is, then the last 60 events (30 until 8 Dec 2026), one a line: milliseconds since the owner's tap, the session number,
the event, a code. **Copy** puts it on the clipboard. It is kept in memory only (`HudhudListen.micLog`), cleared when the
app's process ends, never written to the disk and never sent. A row has no field for words or sound
(`HudhudMicFlowTest` checks the row's fields and every method's parameters by reflection).

| Event | Code |
|---|---|
| `TAP` | 0; the owner tapped the round button (times count from here) |
| `ARM` / `REOPEN` | the session number; a start from a tap / from the conversation |
| `CHIRP_WAIT`, `GAP_WAIT` | milliseconds waited for the ready call (or the speech tail) / for the minimum gap |
| `ASK_PHONE` | Android 13+: the phone was asked which languages it has |
| `MIC_START` | 0 online recogniser, 1 on the phone, 2 the same turn's next session, 3 a segmented session on the phone (Android 13+), 4 a fresh recogniser for the same turn |
| `READY`, `SPEECH`, `FIRST_WORDS` | the recogniser is ready / heard sound / the first words came (never which) |
| `CARRY_ON` | how many carry-ons (always 1) |
| `CLOSE_QUIET`, `CLOSE_LONGEST`, `STOP_TAP` | Hudhud closed after the quiet wait / at the longest question / the owner's stop |
| `RESULTS` | how many guesses the recogniser handed over |
| `ERROR` | Android's `SpeechRecognizer` error code: 1 network timeout, 2 network, 3 audio, 4 server, 5 client, 6 speech timeout, 7 no match, 8 busy, 9 permissions, 11 server disconnected, 12 language not supported, 13 language unavailable |
| `FINAL_WAIT_OVER` | the recogniser did not hand its words over in 1.2 s; the last words heard were used |
| `HEARD` | how many guesses went to the sheet |
| `NOTHING` | nothing heard: the calm line |
| `TROUBLE` | `HudhudEars.Trouble` number: 0 nothing heard, 1 offline, 2 pack missing, 3 not offline here, 4 busy, 5 mic, 6 other |
| `CANCEL`, `MIC_OFF` | the listening was cancelled / the recogniser was released (the microphone really closed) |
| `IGNORED` | an event the table does not allow now: 0 ARM, 1 OPENED, 2 WORDS, 3 CARRY, 4 CLOSE, 5 HEARD, 6 NOTHING, 7 FAILED, 8 CANCEL |
| `SPEAK_START`, `SPEAK_END`, `SPEAK_STOPPED` | his voice began / ended by itself / was stopped (code 1: failed) |
| `REOPEN_REFUSED` | `HudhudListen.Reopen` number: 0 YES, 1 not conversing, 2 max turns, 3 not understood, 4 not spoken to the end, 5 already re-opened for this answer, 6 after silence, 7 after a fault, 8 cancelled, 9 sheet closed, 10 app in background, 11 speaking, 12 busy |
| `SHEET_CLOSED` | the sheet closed |
| `NO_READY` | the recogniser took the start but said neither ready nor a fault within `READY_WAIT_MS`; let go |

How to read a bad case: two `MIC_START` lines with no `TAP` or `REOPEN` between them, other than one `CARRY_ON`, would
break rule 1. Two `MIC_OFF` → `MIC_START` pairs less than 600 ms apart would break rule 4. A `REOPEN` without a
`SPEAK_END` before it would break rule 3.

## Not verified without a phone

8 Dec 2026 additions: whether the owner's recogniser honours the segmented session (SEGMENT rows), plays its own sound per
session, how long a re-opened session takes to be ready (the gap in which a word can be lost), whether it answers "busy" or
"client" when opened again (FRESH rows); the halo's look at 360 dp, 150% text and at night; that the press animator and the
picture cross-fade do not fight on the phone.

The app module is compiled first by CI. Not checked here: how a given phone's recogniser orders its callbacks
(`onReadyForSpeech` vs `onPartialResults` vs `onResults` after `stopListening`); whether the phone plays its own earcon
for the carry-on's restart; whether the speech engine's `onStop` comes after `onDone`; the dialog's look in the nine
languages.

## 22 Dec 2026

- A recogniser that ends a silent session by itself is opened again once at most (`HudhudListen.SILENT_RESTARTS` = 1).
- The status word says what is true (`HudhudVoiceMode.status`): "getting ready" until the recogniser is ready, "listening" while it hears,
  "heard you" after its end of speech, "voice is coming" until the phone's voice is really heard, then "speaking".
- Why nothing was heard has one table (`HudhudListen.troubleCard`): not allowed, busy, fault, service, offline, pack. The phone's voice
  search box opens only from the owner's tap.
- The phone's voice has `VOICE_WAIT_MS` to be ready and `speechLongest` to end; then the answer stays written (`VOICE_LOST` 0 and 1).
- Another app taking the sound for good, or for a moment while he speaks, ends the talk (`SOUND_TAKEN`).
- "Hear again" and his settings let the microphone go first (`takeTurnFromMic`).
