# Review sweep (14 Dec 2026, BC-947)

A no-flip guard for engine changes. `corpus.txt` holds ~10,000 invented sentences from seven independent reviews (the seventh review's probe sets and a sample of its typed-spelling variants were added on 14 Dec 2026) (lines `@book A,B` set the
book; `a || b` lines are recogniser n-best guesses). Run the engine of two builds over it and read every changed reading; a changed
money DRAFT (side, amount or man) must be intended before a commit.

1. Build the engine-only classes of a commit (about 2 minutes): the engine files of `scripts/shared_harness/run.sh`, its stubs, the generated
   `W.kt`, `HudhudModelTest.kt` and `Probe2.kt`, compiled with K2JVMCompiler into a classes folder.
2. Run with the working directory `shared/` (so `sense.bin` is found; Probe2 refuses to run without it):
   `java -cp <classes>:shared/src/jvmSharedTest/resources:<kotlin runtime> com.innovation313.roshankhata.data.Probe2 "<default book>" corpus.txt > out.txt`
3. `python3 cmp.py base.txt new.txt` lists every changed reading; `DRAFT` lines are changed money drafts.

`AliasProbe.kt` (14 Dec 2026, plan section 15.5) is run the same way (`... AliasProbe "<default book>" corpus.txt`): every sentence that
says "Kamran" is said again with a confirmed alias and must read either as the real name reads or as it read with no alias.

`MicProbe.kt` (14 Dec 2026, BC-1003) is compiled and run the same way (`... MicProbe "<default book>" corpus.txt`): each sentence (the
first guess of an `a || b` line) as the Khata screen's microphone reads it — `VoiceEntry.parse`, `SpokenParties.met` and
`KhataMicDraft.agreed` — printed `MIC(amount,side,man)`. Compare it line by line with Probe2's output of the same build: a line where
the microphone fills an amount or a side and Hudhud drafts nothing is a path round Hudhud's guards.
