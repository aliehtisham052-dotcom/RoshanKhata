# Hudhud's microphone: when it opens and when it closes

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
| LISTENING | - | - | HEARING | - | CLOSING | DONE | DONE | DONE | DONE |
| HEARING | - | - (1) | HEARING | HEARING | CLOSING | DONE | - (2) | DONE | DONE |
| CLOSING | - | - | CLOSING | - (3) | - | DONE | DONE | DONE | DONE |
| DONE | ARMING | - | - | - | - | - | - | - | - |

`-` means not allowed: the event is ignored and noted in the mic report as `IGNORED` with the event's number (below).
(1) The carry-on's new recogniser session reports ready again; ignored, so the sheet is not told "listening" twice.
(2) Words were heard, so the listening cannot end as "nothing heard".
(3) A microphone Hudhud or the owner closed never carries on.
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
| `HudhudEars.again()` | `startListening` once more for the carry-on (`MIC_START` code 2) | `carryOn` and `step(CARRY)`; skipped if closed or cancelled meanwhile |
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

Voice settings (the sheet's gear, or More → Hudhud's voice) → **Tools** (the folded row at the foot) → **Mic report**.
A dialog shows what it is, then the last 30 events, one a line: milliseconds since the owner's tap, the session number,
the event, a code. **Copy** puts it on the clipboard. It is kept in memory only (`HudhudListen.micLog`), cleared when the
app's process ends, never written to the disk and never sent. A row has no field for words or sound
(`HudhudMicFlowTest` checks the row's fields and every method's parameters by reflection).

| Event | Code |
|---|---|
| `TAP` | 0; the owner tapped the round button (times count from here) |
| `ARM` / `REOPEN` | the session number; a start from a tap / from the conversation |
| `CHIRP_WAIT`, `GAP_WAIT` | milliseconds waited for the ready call (or the speech tail) / for the minimum gap |
| `ASK_PHONE` | Android 13+: the phone was asked which languages it has |
| `MIC_START` | 0 online recogniser, 1 on the phone, 2 the carry-on's restart |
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

The app module is compiled first by CI. Not checked here: how a given phone's recogniser orders its callbacks
(`onReadyForSpeech` vs `onPartialResults` vs `onResults` after `stopListening`); whether the phone plays its own earcon
for the carry-on's restart; whether the speech engine's `onStop` comes after `onDone`; the dialog's look in the nine
languages.
