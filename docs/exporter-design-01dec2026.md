# OUTCOMES.tsv exporter: design (Agent E, 01 Dec 2026)

Status (updated 2 Dec 2026): BUILT, first full compile is CI (see section 10). The plain half (input, cells, output,
custody) compiled and ran here against the shared harness's classes (13 tests OK); the Room half was compiled only as far
as the harness allows (every error left was an unresolved Room / answer-layer type, as expected). Sections 1-9 are the
1 Dec design as written; section 10 says what was built and where it differs.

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

## 10. Built (2 Dec 2026)

Files (new only; no edit to `jvmSharedMain` or to an existing test):

| File | What it is |
|---|---|
| `shared/src/desktopTest/kotlin/.../data/HudhudOutcomesExport.kt` | Plain part: input TSV by header name (`id`, `sentence`, optional `language`, every other column ignored), the cells, the output bytes, custody of both paths. No Room: the harness compiles it |
| `shared/src/desktopTest/kotlin/.../data/HudhudOutcomesExporterFormatTest.kt` | 13 tests of the plain part (cells in the converter's shapes, a staff id never read as a customer, refusals never echo a sentence, protected names and their look-alikes, git-tree, hard-link, link, overwrite, mode 0600) |
| `shared/src/desktopTest/kotlin/.../data/HudhudOutcomesExporterTest.kt` | The run over a Room book: `exportsTheFileTheOwnerAsksFor` (env-gated) and two fixture tests (18 invented sentences as OWNER and as CASHIER, held byte for byte to the contract files) |
| `shared/src/desktopTest/resources/exporter/outcomes-fixture-{owner,cashier}.tsv` | The contract files (ids and codes only; not under a `hudhud/` resources folder, so the data manifest's scope does not take them) |
| `scripts/test_hudhud_predictions.py`, class `ExporterContractFiles` | Feeds both files through the converter and the evaluator: decisions per id, safety counts, a planted cashier leak and a planted write counted, the Kotlin header held to the converter's column list, a `window` column refused today |

Where it differs from sections 3-6 (each a decision made while building; the owner may undo any):

1. **Columns**: `id outcome why meaning side amount person product wrote role figure_shown` (the converter's full list as of
   D40 and gate-metrics section 7), by name. `window` is computed and written only with `HUDHUD_EXPORT_WINDOW=yes`; the
   converter's column list does not have it yet, so such a file is refused there (pinned by
   `test_a_window_column_is_refused_today`). Adding `window` to `hudhud_predictions.OPTIONAL` is a converter change for later.
2. **Input header**: `id` and `sentence` required, `language` optional (default `ur-Latn`).
3. **Environment**: `HUDHUD_EXPORT_IN`, `HUDHUD_EXPORT_OUT` (both or neither; neither = the test returns, green),
   `HUDHUD_EXPORT_ROLE` (OWNER default, MANAGER, CASHIER, LOCKED; one file per role, the same ids),
   `HUDHUD_EXPORT_PROTECTED_OK=yes` (a SECOND yes needed to read a path named like a protected set: sealed, reserve,
   situations, test-a, look-alikes, Urdu/Hindi spellings, 8.3 short names; the rule mirrors `scripts/hudhud_paths.py`, a
   subset of its look-alike table), `HUDHUD_EXPORT_WINDOW=yes`.
4. **Custody** (mirrors `hudhud_testa_eval.read_bytes` / `refuse_inside_repo`): input outside every git tree, not a link,
   one hard link, read once; output outside every git tree, never under a protected name (no override), never in the input's
   own folder (a `.tsv` there is read as exam sentences by `hudhud_sets.sealed_records`), never over anything (a dangling
   link included), created 0600. Prints SHA-256 of both files and counts only.
5. **Reading**: `Hudhud.understand(sentence, names, HudhudRealPages.forApp(language), tag, goods, null, staff)` with the
   shipped sense; staff names only where `AnswerGate.staff()` (as the panel). Each sentence alone (no `before`).
6. **Outcome**: an exception from `AnswerBook.answer` becomes `AnswerBook.failed(env)` (what the platforms show), so the
   Coordinator itself says ERROR `read_failed`; an exception from the reader is ERROR `engine_failed`.
7. **side** = the engine's own side, lower case (`receive pay in out`), the design's proposal. STILL OPEN: the gold
   writers' side words (the evaluator's own test fixture uses `to_get`); folding is one table, `SIDE_CELL`. Until it is
   decided, a real Test A run will read every asserted side as wrong: loud, not silent.
8. **person**: the fixture book's own name for the ONE person, looked up by the ask's kind: staff ids for Record
   STAFF_PAY/STAFF_PAID/ATTENDANCE/STAFF_PERSON, nothing for Counter (ids of unknown kind), customers otherwise.
   `HudhudEntities.of` alone would have read Hamid Khan's staff id 1 as customer 1 (Ali Raza): a false wrong person.
9. **wrote** = HudhudSentenceWritesNothingTest's whole snapshot (fingerprint, row counts, audit_log's highest id, every
   table's content hash) before and after each sentence; its coverage limits are that test's (preferences not covered).
10. **figure_shown** = an owner-only marker (every HudhudRolesTable marker behind REPORTS / STAFF / SETTINGS plus the
    write test's purchase rate, invoice total and margin) in the card, its chips or its speech, OR a reading whose roles-table
    gate is not OPEN that carried a figure, rows or money (a cashier's own sales today excepted). Role-independent, so an
    OWNER run is the positive control (5 YES rows in the fixture). This decides gate-metrics section 7 open point 2 as the
    write test decides a leak; broader than "money figure" (an email or a bank account counts).
11. **Book**: HudhudSentenceWritesNothingTest's seed (Ali Raza, Bashir Ahmad, Tariq Butt, Urea, staff Hamid Khan and Imran
    Shah, every marker), phone numbers 0300 000000x, clock 15 Jun 2026 12:00 UTC. STILL OPEN: the sealed gold must be
    written against this book or the owner names another.

How the owner runs it (his PC, Gradle and the repository there; the exam file outside the repository; PowerShell):

    $env:HUDHUD_EXPORT_IN="D:\exam\in.tsv"; $env:HUDHUD_EXPORT_OUT="D:\runs\OUTCOMES.tsv"; gradle :shared:desktopTest --rerun --tests "*HudhudOutcomesExporterTest*" --no-daemon

(`--rerun`: Gradle does not see an environment variable as an input and would otherwise skip a test task it ran before. A
file in a folder named like the sealed set also needs `$env:HUDHUD_EXPORT_PROTECTED_OK="yes"`; a cashier file
`$env:HUDHUD_EXPORT_ROLE="CASHIER"` and another OUT name.) The counts are in
`shared/build/test-results/desktopTest/TEST-com.innovation313.roshankhata.data.HudhudOutcomesExporterTest.xml` (system-out;
hashes and counts only). Then `python3 -I scripts/hudhud_predictions.py D:\runs\OUTCOMES.tsv D:\runs\PREDICTIONS.tsv --no-data none`
(or `money`) and the evaluator.

What CI proves on the next push (`:shared:desktopTest`, Windows and Linux jobs): the Room half compiles; the 18 fixture
sentences give exactly the contract files as the owner and as a cashier (every cell; no sentence in the file; no write;
the cashier sees no owner-only fact, the owner sees at least 3); an existing output is never overwritten. The reading cells
(meaning, side, amount, person, product, window) of all 36 rows were checked here through the harness against both the
committed `Hudhud.kt` (HEAD 1ddb356) and the working copy being edited on 2 Dec: identical. The outcome, why, wrote and
figure_shown cells were reasoned from the answer-layer source, not run: CI is their first run, and a mismatch names only
the id and the column.
