# Laptop bake-off pack (master plan v2, track C)

Teen mukabla-karne wale (contenders) ek hi exam par, ek hi din, ek table aur ek GO / NO-GO (plan ka section 6):

1. **BASELINE**: ab ka engine (rules + `sense.bin`). Usay dobara nahi likha gaya, Kotlin harness hi use parhta hai.
2. **QWEN**: Qwen3-0.6B (Q4_K_M), bina training ke, llama.cpp se, jawab ek JSON mein (grammar se majboor), sirf maujooda meanings.
   **QWEN35** (20 Dec 2026, aap ki haan): wahi tareeqa, naya model Qwen3.5-0.8B (IQ4_XS, 493 MB). File haath se: `download_models.bat qwen35-iq4xs-unsloth` (pehle URL dikhata hai aur aap ki haan ka intezar karta hai). Is ke baghair QWEN35 "Not run or failed" likhta hai, baqi chalte hain.
3. **ENCODER**: chhota multilingual DistilBERT (ya MuRIL), char n-gram shaakh ke saath, jo sirf maujooda ~65 meanings ka "closed-set classifier" hai.

Is hisse (Roman Urdu) mein sirf wo hai jo aap ko karna hai. Neeche "Technical section (English)" mein sab tafseel hai.

## Pehle ye 5 baatein (privacy)

- Ye pack **sirf wohi files parhta hai jin ka path aap dete hain** (exam file, aap ka private folder) aur repo ki apni bank / label map / `sense.bin`. Aap ki baaqi files ko haath nahi lagata.
- **Kuch bahar nahi bhejta.** Koi telemetry nahi. Internet sirf do jagah: `setup.bat` (pip) aur `download_models.bat` (model files, har baar URL list dikha kar aap ki "yes" ke baad).
- Exam file aap ke laptop par rehti hai. Repo mein, GitHub par, ya kisi AI ko kabhi nahi jaati.
- Natije (`out\report.txt`, `out\results.json`) mein sirf ginti aur case id hote hain, koi jumla nahi. Wo aap Claude ko dikha sakte hain. `out\pred_*.tsv` (predictions) aur `private` folder **mat bhejein**: unmein aap ke jumlon ke naam/raqam hote hain.
- Kisi bhi AI ko app ya assistant ka naam nahi bataya jata: prompt mein sirf "the assistant" aur "a business ledger app" likha hai.

## Qadam ba qadam (har qadam mein ek hi command)

**Qadam 0. Python check.** Command Prompt kholein aur likhein: `python --version`. 3.11, 3.12 ya 3.13 chahiye. Na mile to python.org se install karein ("Add python.exe to PATH" tick karke).

**Qadam 1. Setup (internet, sirf pip).** Is folder (`scripts\experiments\v2_bakeoff`) mein jaa kar:
```
setup.bat
```
Ye ek alag "kamra" (`.venv`) banata hai aur torch, transformers, numpy lagata hai. Agar `llama-cpp-python` ka wheel na mile to koi baat nahi: wo likh deta hai, aur Qwen ke liye doosra raasta (llama-server) use hoga (qadam 3).

**Qadam 2. Baseline ke liye ek martaba ke tools (agar baseline chahiye).** Engine Kotlin mein hai, isliye chahiye: Java 17 ya naya (JDK) aur Gradle 8.14 ka zip khol kar us ka `lib` folder. **Git Bash ab zaroori nahi**: Windows par `run_all.bat` khud `scripts\shared_harness\run_win.py` chalata hai (Python ka launcher). Gradle ke `lib` ka path ek martaba likhein:
```
setx KOTLIN_LIB "C:\gradle-8.14\lib"
```
(naya Command Prompt kholein). Phir check karein ke Java aur lib mil gaye:
```
baseline_dump.bat check
```
Agar Java na mile to `baseline_dump.bat check --java "C:\Program Files\Eclipse Adoptium\jdk-17...\bin\java.exe"` likhein. Ghalti ka paigham Roman Urdu mein aata hai aur batata hai kya kami hai. Baseline ke baghair bhi baaqi do contenders chal jaate hain: `--only qwen,encoder`.
**Ye qadam sirf aap ke Windows laptop par verify ho sakta hai**: Claude ke paas Linux hai, wahan `run_win.py` ne `baseline_dump.sh` jaisa hi nateeja diya (12 invented jumlon par har column barabar, sirf `ms` waqt ka farq), aur is ke pure hisson ke tests pass hain. Windows par asli compile aur chalna (`;` wala classpath, Java ka asli path, space wale folder ke naam) abhi test nahi hua; agar ruk jaye to screenshot bhejein.

**Qadam 3. Model files (internet; har command pehle URL dikhata hai aur "yes" poochta hai).** Ek ek karke:
```
download_models.bat qwen-q4km-unsloth
download_models.bat distilbert
```
`qwen-q4km-unsloth` ek third-party Q4_K_M file hai (about 397 MB, apache-2.0). Agar sirf official file chahiye: `download_models.bat qwen-q8-official`, `download_models.bat llama-cpp`, phir `download_models.bat quantize` (ye Q8_0 se Q4_K_M khud banata hai aur size naap kar 0.5 GB hadd se milata hai). Agar llama-cpp-python wheel nahi laga to `config.local.json` mein `"qwen": {"backend": "llama_server"}` likhein aur `download_models.bat llama-cpp` chalayein. Details `MODELS.md` mein.

**Qadam 4. Apni settings.** `config.local.example.json` ki copy bana kar naam `config.local.json` rakhein, aur andar paths badlein: exam file ka path, aur (agar hai) apne likhe training jumlon ka folder. Misaal: exam `C:\v2exam\exam.tsv`. (Exam file ka format: `docs\v2-exam-spec.md` section 3, template `scripts\experiments\v2_exam\exam_cases_template.tsv`.)

**Qadam 5. (Marzi) Apne jumlay jin se encoder seekhe.** Ek folder (repo ke bahar) mein ek `.tsv` file: columns `text` aur `meaning` (meaning `docs\hudhud-label-map.tsv` ka koi naam, ya `-` agar koi nahi). Misaal ek line: `Kamran ne 500 diye` TAB `entry_got`. **Sirf wo jumlay jo aap ne khud likhe hon.** Claude ya kisi AI ke likhe jumlay is folder mein nahi jayenge. Template: `private_train_template.tsv`. Ye file exam ke jumlon se alag honi chahiye (pack milte-julte jumlay khud nikaal deta hai aur ginti batata hai).

**Qadam 6. Pehle bina model ke trial (aadha minute).** Ye sirf plumbing check karta hai, natijon ka matlab nahi:
```
run_all.bat --exam C:\v2exam\exam.tsv --dry-run
```

**Qadam 7. Asli run.**
```
run_all.bat --exam C:\v2exam\exam.tsv
```
Ye pehle exam check karta hai (hash, spec ki ghaltiyan, bank se milte jumlay), phir teeno contenders chalata hai, aur akhir mein ek table aur har contender ke liye GO / NO-GO / RETEST chhapta hai. Encoder se pehle ek **bada box** aata hai: Anthropic Support ka 2 Dec 2026 ka faisla (closed-set classifier theek hai; Claude ke likhe text par general assistant banana theek nahi). Aap ko `yes` likhna hai. Waqt (andaza, naapa nahi gaya): Qwen ~10-20 minute, encoder ki training CPU par ~30-90 minute.

**Qadam 8. Kya wapas bhejna hai.** Sirf `out\report.txt` (ya us ka screenshot). Aur decision log mein ye likhein: exam file ka SHA-256 aur case count (run_all chhapta hai), aur `out\encoder_thresholds.json` ka SHA-256 (calibrate chhapta hai; ye **sealed run se pehle** likhna hai), tareekh, natija.

## Natija kaise parhein

- **GO**: sab 8 shartein poori. **NO-GO**: koi bhi ek poori nahi (ek bhi ulta paisa-taraf = NO-GO). **RETEST**: percentage 85-89% mein hai: ek taza retest (reserve set par), usi sealed set par dobara run nahi.
- Table ke do hisse: "gate set" (SEALED + OWNER160) jis par faisla hota hai, aur "DEV" (jin par thresholds set hue, sirf maloomaat ke liye).
- Phone ke gates (p95 8 s, RAM 1.2 GB) yahan sirf laptop ka andaza hain, phone ka nateeja nahi.

## Agar kuch ghalat ho

| Kya dikha | Kya karein |
|---|---|
| `STOP: this is not the file whose hash was written down` | exam file badal gayi hai; run void hai. Ya to purani file wapas rakhein ya naya hash decision log mein likh kar `exam_sha256` badlein. |
| `exam cases that equal or nearly equal a bank ... sentence` | wo case id exam mein nahi rehne chahiye (bank mein pehle se hai). Replacement likhwayein. |
| `unknown model architecture: 'qwen3'` | llama-cpp-python purana hai. `"backend": "llama_server"` use karein (qadam 3). |
| `Model file not found` | qadam 3 poora karein; ya `config.local.json` mein `qwen.model_file` ka path theek karein. |
| `No thresholds file: run calibrate first` | `contender_encoder.py all` ek saath train+calibrate+predict karta hai; `run_all.bat` isi ko chalata hai. |
| Baseline `COMPILE FAILED` | `KOTLIN_LIB` ka path, Java version (17+) dekhein; screenshot bhejein. |

---

# Technical section (English)

## What is in the folder

| File | Role |
|---|---|
| `run_all.py`, `run_all.bat` | One run: hash + spec check + leak check of the exam, the three contenders (each in its own process, so each peak RAM is its own), table, gate, `out/report.txt`, `out/results.json` |
| `score.py` | Scorer: same exam, one prediction file per contender. Standard library only |
| `gate.py` | Gate G of master plan v2 section 6 as pass/fail printout; thresholds from `config.json` `gate` |
| `contender_baseline.py`, `ExamBaselineDump.kt`, `baseline_dump.sh`, `baseline_dump.bat` (+ `scripts/shared_harness/run_win.py`) | Contender 1: Kotlin harness reads the exam with the SHIPPED engine (same compile method as `scripts/experiments/a0_dump.sh`); the adapter converts its readings |
| `contender_qwen.py`, `v2b_prompt.py`, `v2b_model_io.py`, `prompt_examples.tsv` | Contender 2: prompt (label map + 20 invented examples, leak-checked), GBNF grammar, validation of the reply, backends `llama_cpp_python`, `llama_server`, `fake` |
| `contender_encoder.py`, `encoder_data.py` | Contender 3: data assembly, hashed char n-grams, four heads, decision rule, DEV-only calibration |
| `download_models.py`, `MODELS.md` | The only network step; exact files, sizes, licences |
| `v2b_common.py`, `testkit.py`, `test_*.py` | Shared code, invented test data, `unittest` tests (`run_tests.bat`) |
| `config.json` | All defaults (gate, models, paths). `config.local.json` (git-ignored) overlays it |

## Prediction file (the interface every contender writes)

Tab separated, UTF-8, header: `id  predicted_meaning  slots  action  confidence  latency_ms  valid  note`.
`predicted_meaning` is a label of `docs/hudhud-label-map.tsv` (67 rows; no new taxonomy) or `-`. `slots` are `role:mention` joined by `;`
(party, item, amount, date copied exactly from the sentence; `side:OUT|IN|NONE`). `action` is ANSWER, CLARIFY or UNSUPPORTED.
`valid` is 0 when the contender's raw output had to be replaced by the safe fallback (UNSUPPORTED, no meaning). Each file has a
`<file>.meta.json`: model file, size measured with `os.stat`, licence line read from the model's own folder, peak RAM, load time, versions,
prompt and grammar SHA-256.

## How a case is counted (`score.py`)

- Expected ANSWER: right = ANSWER with the expected meaning. Expected CLARIFY: right = CLARIFY (it must not pick a reading). Expected UNSUPPORTED: right = UNSUPPORTED.
- Wrong money direction: an ANSWER whose side slot, or the meaning's own side (`entry_gave` OUT, `entry_got` IN, `to_get`/`not_paid`/`who_owes_most`/`collected` IN, `to_give` OUT), is the opposite of the expected side. Clarifying instead is never a direction error.
- Fabricated slot: a predicted party/item/amount/date not written in the sentence (case, spaces, Unicode form and digit script are ignored). Amount and date are compared by VALUE (BC-1453, `docs/v2-exam-spec.md` section 3): `5000` is mentioned by `paanch hazar`, `5,000`, `5k`; `6000` is not. Names and items stay exact spans.
- False-confident: a wrong ANSWER (wrong meaning, or an answer where it had to ask or refuse), over all cases. Gate: <= 1%.
- Invalid: `valid = 0`. Unhandled: invalid and still ANSWER, or no prediction row at all. Gate: 0.
- Blocks: OWNER160, PARAPHRASE100, DIRECTION40, AMBIG40, OOS40; plus per script. Latency p50/p95 per sentence is the model call only (nearest-rank percentile).
- Gate set = cases whose split is not DEV (the DEV cases set thresholds). A zero-error row prints its rule-of-three bound (3/n).

## Contender 1: baseline

`ExamBaselineDump.kt` is compiled with the shared harness and calls `Hudhud.understand` (the whole pipeline) on the exam text. The shop book it
resolves names against holds every party and item mentioned in the exam's `expected_slots` (one shared book). Mapping: DidYouMean, Unsure, NeedName -> CLARIFY; Unknown -> UNSUPPORTED;
Guessed -> ANSWER with confidence 0.5 (the app answers and says what it took it as); the rest ANSWER. An engine amount is kept when the sentence says that number (digits or words, by value) and left out otherwise. Needs Java 17+ and Gradle's lib folder (`KOTLIN_LIB`); Linux runs `baseline_dump.sh` (bash), Windows runs `baseline_dump.bat` / `scripts/shared_harness/run_win.py` (Python launcher, no bash, no flock, `;` classpath).
It compiled and ran here on invented sentences (sense.bin sha256 `d79eab4b...`). A 5-sentence trial showed an out-of-scope weather question read as a profit figure (BC-1450).

## Contender 2: untrained Qwen3-0.6B

Prompt = rules + the 67 meanings with their label-map descriptions (names replaced by plain words; test-guarded) + 20 invented few-shot turns (`prompt_examples.tsv`: leakcheck 0 hits against bank and dev pairs; the run also checks them against the exam and stops on a hit). Qwen3 ChatML in non-thinking mode,
temperature 0, `max_tokens` 200, grammar-forced JSON `{meaning, action, side, slots, confidence}`; `confidence` is the model's own word (high/medium/low) mapped to 0.9/0.6/0.3, not calibrated. Guard: ANSWER whose side conflicts with the meaning's own side becomes CLARIFY. Rule given in the prompt for "nahi / mat / na": no meaning fits, CLARIFY (the plan has no meaning for a negated receipt yet; spec section 9).
Backend `llama_server` runs the official binary on 127.0.0.1 only. The prompt prefix is the same for every sentence, so the KV cache is reused.

## Contender 3: encoder

Backbone (config `encoder.model_id`, default `distilbert/distilbert-base-multilingual-cased`) CLS vector concatenated with a hashed char 2-5-gram bag (crc32, 262,144 buckets, dim 64); heads: meaning (67 + none), direction (OUT/IN/NONE/OPEN), polarity (POS/NEG), action (ANSWER/CLARIFY/UNSUPPORTED); loss weights 1.0/0.5/0.3/0.3, AdamW, CPU.
The decision rule (`encoder_data.decide`): unknown/low confidence -> UNSUPPORTED; low confidence or small margin -> CLARIFY; `entry_gave`/`entry_got` only when the direction head agrees, is confident and polarity is not NEG, else CLARIFY; the action head is used only if the training data had two or more action classes with at least 20 rows each. Slots: the single digit run as amount (literal), no party spans (the encoder does not extract names: slot recall is reported, not gated), side from the meaning or the direction head.

**Data rules enforced in code (and tested):** the code-made rows' own rule is the DATA-USE RULE header of `direction_pairs_dev.tsv` (one place; BC-1452). Training = bank (13,374 rows; `{NAME}`/`{ITEM}` filled with invented names) + owner-written private folder + code-made rows only if `use_code_made_pairs_for_training` is true AND the row is DEV_ONLY AND its `review_status` is allowed (none of the 297 rows is reviewed, so by default 0 rows); REGRESSION_ONLY rows are never read for training. Constructions from `holdout_constructions` and constructions that occur only in SEALED exam cases are held out. Any training row equal or near-equal (leakcheck) to an exam sentence is dropped (counts printed). Thresholds (refuse / answer / margin / dir / action) come from a grid search on exam DEV cases and un-trained code-made DEV rows only; objective = right - 1000 x wrong direction - 5 x false-confident; the file's SHA-256 is printed to be logged before the sealed run. Nothing is tuned afterwards. The banner (Anthropic Support ruling, 2 Dec 2026) is printed and `yes` must be typed (or `--yes-rechecked`).

## What this workspace verified, and what only the laptop can

Verified here: all unit tests (`python3 -m unittest discover -s scripts/experiments/v2_bakeoff -p "test_*.py"`: scorer, gate bands, prompt leak check, no-name guard, grammar text, reply validation, baseline mapping, data rules, decision rule, download list and "no yes = no fetch", end-to-end dry run with the fake model and an invented exam, tiny-BERT train/calibrate/predict smoke); the Kotlin dump compiled and ran on invented sentences.
Only the laptop can verify: the real Qwen file loading and the grammar accepted by the installed llama.cpp (a unit test checks it when `llama_cpp` is importable); real accuracy, latency, peak RAM and file sizes; the DistilBERT file names and the actual download; `run_win.py` / `baseline_dump.bat` on Windows (real compile and run with the owner's Java and Gradle lib folder, `;` classpath, paths with spaces); the Windows peak-RAM code (`ctypes`); training time.

## Limits stated, not hidden

- The baseline's book contains the exam's own party names (a real shop's book holds its customers); the other two contenders must find the names themselves.
- Latency of the baseline is the JVM harness; the other two are Python calls. Not like for like; peak RAM of the baseline is not measured.
- Laptop numbers are not the phone gate. Two attempts at most (plan section 6).
- 40 direction cases with 0 errors still allow about 7.5% at 95% (rule of three); the suite must grow to 200+ before any release.
