# OUTCOMES.tsv exporter: design (Agent E, 01 Dec 2026)

Status: DESIGN ONLY. Nothing was compiled or run. Nothing was written in the repo.

## 1. Can Kotlin build here? No (checked)

| Check | Result |
|---|---|
| JDK | OpenJDK 21.0.13.1 present |
| Gradle | system `gradle` 8.14.3 at /opt/gradle (Kotlin 2.0.21 embedded). The repo has NO `gradlew` and no `gradle/wrapper` |
| Offline cache | `~/.gradle` is 179 MB but `caches/modules-2/files-2.1` does not exist: no dependency artifacts |
| `gradle --offline :shared:jvmSharedTest --dry-run` | BUILD FAILED at root `build.gradle.kts` line 16: plugin `com.android.application:8.11.1` not found in Google / MavenRepo / Gradle Plugin Portal. The desktop build still needs the Android Gradle plugin because the root build applies it |
| Network | `curl` to repo.maven.apache.org, dl.google.com, plugins.gradle.org, services.gradle.org: `CONNECT tunnel failed, response 403` (allowlist proxy) |
| Maven | `/opt/maven/bin/mvn` exists, but the project is Gradle and Maven Central is blocked the same way |

Also: `jvmSharedTest` is not a runnable task by itself; it is compiled into `:shared:desktopTest` (shared/build.gradle.kts: `desktopTest dependsOn(jvmSharedTest)`). CI runs `gradle ... :shared:desktopTest` (build.yml line 94).

Conclusion: the exporter cannot be compiled or tested here. First run = CI.

## 2. Where the code goes (changes the directive's assumption)

Not `jvmSharedTest`. A coordinator Outcome (ACCEPT/CLARIFY/SAFE_GUESS/REFUSE/DRAFT/NO_DATA/ERROR) is not a function of `Hudhud.understand` alone:
`HudhudCoordinator.outcomeOf(ask, card, text)` needs the ANSWER CARD, and the card comes from `AnswerBook.answer(env, dao, ask, parties)` against a book (NO_DATA = "book holds no record", ERROR = card says the book could not be read). `HudhudNoDataTest` (desktopTest) shows the pattern: `DesktopDatabase.open(file)`, `dao.partiesWithBalanceOnce()`, `HudhudRolesEnv(now, viewer=false, locale)`.

New file (new file only, no edits to existing ones):
`shared/src/desktopTest/kotlin/com/innovation313/roshankhata/data/HudhudOutcomesExporterTest.kt`
Test unit of invented sentences (round-trip) goes beside it: `HudhudOutcomesExporterFormatTest.kt` (pure formatting, could sit in jvmSharedTest).

## 3. Interface

Environment variables (both absent = test returns at once, passes, writes nothing; use `Assume`-free early `return` so CI shows green, not skipped):
- `HUDHUD_EXPORT_IN`  path to input TSV, header `id<TAB>language<TAB>sentence` (extra columns ignored; a sealed Test A file works as it is: its columns include id, language, sentence)
- `HUDHUD_EXPORT_OUT` path to OUTCOMES.tsv to create. Refuse if it exists (never overwrite). Refuse if either path is under a git work tree (same custody rule as the converter and the evaluator; check by walking up for `.git`)

Output header (the converter's columns, by name): `id outcome meaning side amount person why`. One row per input id, input order. NO sentence column, ever. Prints counts only (rows, rows per outcome), never a sentence.

## 4. Per row

1. `HudhudSense.use(HudhudModelTest.shippedModel())` once, in `init`, as `HudhudEntityMetricsTest` does.
2. `val ask = Hudhud.understand(sentence, names, topics, lang, goods, before=null)` with the same fixture lists the held-out test uses (names ids 1-9, goods ids 101-107). The sealed run must use the SAME book the evaluator's gold was written against; that book choice is the owner's/plan's to fix (not decided here).
3. `val card = runBlocking { AnswerBook.answer(env, dao, ask, parties) }` with a fixture DB, `HudhudRolesEnv(now, viewer = false, locale = Locale.forLanguageTag(<language>))`. Wrap in try/catch: on any exception write outcome `ERROR` with why `read_failed` (never the exception text).
4. `val v = HudhudCoordinator.outcomeOf(ask, card, { env.getString(it) })`.
5. Cells:
   - `outcome` = `v.outcome.name` (the converter accepts exactly the engine enum names: ACCEPT CLARIFY SAFE_GUESS REFUSE DRAFT NO_DATA ERROR; no mapping is needed in Kotlin, the converter maps them to ACCEPT/CLARIFY/REFUSE and holds NO_DATA / ERROR behind `--no-data` / `--error`)
   - `why` = `v.why` (id-like reason code)
   - `meaning` = `HudhudShown.of(ask)` (test-source helper, e.g. `Figure:TO_GET`)
   - `side` / `amount` / `person` from `HudhudEntities.of(ask)` (`Carried`): see 6
   - Unasserted = `-`.

## 5. Mapping engine outcome to converter decision (as the converter already does)

ACCEPT, DRAFT, SAFE_GUESS -> ACCEPT; CLARIFY -> CLARIFY; REFUSE -> REFUSE (evaluator: NONE); NO_DATA and ERROR need an owner flag (open decisions already in the converter docstring). Entity cells survive only on ACCEPT rows.

## 6. Entity cells: open points the owner/plan must fix BEFORE a real run

- side: `Carried.sides` is a set of `Side` {RECEIVE, PAY, IN, OUT}; `sideAsked = true` means the engine asked back (write `-`; the outcome is CLARIFY anyway). Proposal: write the lower-case enum name (receive/pay/in/out). The evaluator folds `-`/space to `_` but the gold's side vocabulary is NOT defined in the docs I read: this must be fixed to one list for the gold writers and the exporter. UNVERIFIED.
- amount: `Carried.amounts` is a list of doubles; write digits only (no exponent; `5000`, `1500.5`), `-` when empty or more than one; the converter refuses other shapes.
- person: gold holds a NAME; the engine holds ids. The exporter must look the id up in the same fixture names list and write that name's text. If the ids map to several spellings of one person (ids 1-5 = Ali Raza), the fixture must give one canonical text. More than one id in `people` = `-` (a choice, not an assertion). Note: `person` is free text for the converter, so the exporter must only ever write a fixture name, never any part of the sentence.
- meaning: gold meaning vocabulary vs `HudhudShown` spelling: UNVERIFIED that they agree; the evaluator has `--ignore-meaning` as the fallback.

## 7. Unit test (invented sentences, no sealed file)

In the same package: a test with 6-8 invented Roman-Urdu / English sentences (e.g. "Ali Raza ko 500 diye", "kitna lena hai") written to a temp TSV (temp dir OUTSIDE any .git), run the exporter function directly (factor the writer as `internal object` with `fun export(inPath, outPath)` so the test does not need env vars), assert: header exact, one row per id, no sentence text in the file bytes, all outcomes in the seven enum names, no existing-file overwrite. The round trip through `scripts/hudhud_predictions.py` and `hudhud_testa_eval.py` is better done as a Python test or a CI shell step reading the file the Kotlin test produced (a JUnit test should not shell out).

## 8. How CI would run it

1. Add to the desktop test job, or a separate small workflow (`workflow_dispatch`): write an invented TSV to `$RUNNER_TEMP/in.tsv` (outside the repo checkout), then
   `HUDHUD_EXPORT_IN=$RUNNER_TEMP/in.tsv HUDHUD_EXPORT_OUT=$RUNNER_TEMP/OUTCOMES.tsv gradle :shared:desktopTest --tests '*HudhudOutcomesExporterTest*' --no-daemon`
2. `python3 -I scripts/hudhud_predictions.py $RUNNER_TEMP/OUTCOMES.tsv $RUNNER_TEMP/PREDICTIONS.tsv --no-data money` (exit 0 or 1 is expected; 2 = refused = fail the step).
3. Run the evaluator on the invented gold + PREDICTIONS.tsv (invented rows only).
4. Upload nothing from `$RUNNER_TEMP` (no artifact step), so no sentence or outcome leaves the runner. For the REAL sealed run the owner runs it on his PC (Gradle + e5 model there), never on CI; sealed rows never go to CI.

Without the env vars the default `:shared:desktopTest` run is unchanged (test returns immediately).

## 9. Not done / unverified

- No Kotlin compiled; every API name above was read from source (Hudhud.kt, HudhudCoordinator.kt, HudhudEntities.kt, HudhudNoDataTest.kt) but nothing was executed.
- `AnswerBook.answer` needs a Room DB; `DesktopDatabase.open` and `HudhudRolesEnv` signatures were read from HudhudNoDataTest, not compiled.
- Side / meaning / person vocabularies versus the sealed gold: open (section 6).
