# Hudhud training data: privacy review, 1 Dec 2026

Scope: the offline chatbot's training, tuning and test data, and the model built from it. Method: read and grep only, on branch `kmp-desktop-16` (HEAD c253491). Nothing was run that changes data. No real personal data is printed here; places are given as file:line. Items marked [UNVERIFIED] could not be checked from this clone. This closes the gap in `docs/g0-freeze-30nov2026.md:94` ("no written privacy review found").

## 1. Facts first

- The repository is public (D21, `docs/decisions-25nov2026.md:40`). Everything tracked is world-readable.
- The clone is shallow: `git rev-parse --is-shallow-repository` = true, 54 commits visible, author on all 54 = Claude. Older history is not here.
- `scripts/check_invented_numbers.py` passes: 39 distinct Pakistani mobile numbers in tracked files, all invented family or listed. `scripts/check_repo_guards.py` passes (includes the shop-name guard).
- Data classes in the manifest (`docs/hudhud-data-manifest.tsv`, 29 rows): bank first round and second round (`shared/hudhud/*.tsv`, `more/*.tsv`), generated `bank.tsv` 13,374 rows, `heldout.tsv` 1,170, `speed_sample.tsv` 293, `review_d.tsv` 1,115, `review_o.tsv` 1,167, `owner_set.tsv` 200, `owner_1000.tsv` 1,000, plus catalog, pages, knowledge atoms and the model `sense.bin`.
- Count of tracked rows with a capitalised Latin word after the first word (a rough name signal, my own count, not a repo check): bank 147 of 13,374; `owner_1000` 906 of 1,000; `owner_set` 183 of 200; `review_d` 476; `review_o` 395. `{NAME}` placeholders: 1,856 bank rows, 0 in the owner and review sets. So the owner and review sets contain literal names, and the only thing that says they are invented is the files' own headers and `hudhud_sets.py:481-484` (ten invented name words) [UNVERIFIED for every name in those files: no script can tell].

## 2. Data classes and where real personal data could enter

| Class | Where | Real personal data today | Entry point |
|---|---|---|---|
| Synthetic bank (Claude-written, `{NAME}`/`{ITEM}` placeholders) | `shared/hudhud/`, `bank.tsv` (RS-02) | None found by the gate rules; labels are Claude's | Low: Claude writes it |
| Rule-labelled and Claude-input rows (P1 additions) | `docs/claude-input-rows-30nov2026.md` | None yet ("no Claude-input row exists yet", section 6) | The additions file, via the cycle gate |
| Owner-written dev sets | `owner_set.tsv`, `owner_1000.tsv` (RS-01) | Headers say names and goods are invented (manifest origin text) | The owner's own questions typed from memory of real customers |
| Review sets D and O | `review_d.tsv`, `review_o.tsv` | Headers say invented | Claude helper sessions |
| Owner's check log (real customers' names, recogniser garbles) | phone only; RS-04 status `rejected` | Yes, by nature | Share of the log to Claude; only the class may enter the repo (`docs/hudhud-field-test-guide.md:27`) |
| Sealed Test A (500 sentences) and reserve R | owner's folder only (RS-05) | Planned: owner, second person, shopkeepers' voice messages (RS-33), another AI (RS-34) | Real questions, names and amounts typed or spoken; voice recordings |
| Planned real owner questions | K1 frames (`docs/k1-frames-form-01dec2026.md`) and the owner's 100 sentences | Not yet collected | The owner typing real customers' names or amounts |

Entry points for real personal data: (a) the owner's own questions (a customer's name, village, amount, phone number); (b) shopkeepers' voice messages (voice is itself personal data; names and numbers are removed only by a person); (c) the check log shared with Claude; (d) photos of screens (this caused BC-077 on 6 Nov 2026: five real numbers reached a public comment and the history was rewritten, `scripts/check_invented_numbers.py:5-7`).

## 3. The name-removal rule and the check

- Rule: plan v1 "Never" 4 and 5 (`docs/hudhud-master-plan-v1.md:23-24`): no real customer name, number or shop name in data, tests or the repository; check-log rows give only a class, retold with invented names. Training text uses `{NAME}`/`{ITEM}` only.
- Phone numbers: CHECK EXISTS. `scripts/check_invented_numbers.py` (CI, `.github/workflows/strings.yml:284`) and `hudhud_sets.phone_problem` (`scripts/hudhud_sets.py:356`) refuse any Pakistani mobile or phone-shaped run that is not the invented family. It does not see landlines, CNICs or other countries' numbers (its own docstring says so, line 15-17).
- Names in new training rows: PARTIAL CHECK. The cycle gate refuses a capitalised Latin word of 3+ letters and the test books' invented names (`scripts/hudhud_cycle.py:49-50, 264`). It does not see names in Urdu, Arabic or Hindi script, lower-case names, or a real name that equals an everyday word. It is not run on the existing tracked sets in CI as a name check [UNVERIFIED: only `hudhud_sets.py --check` runs in CI, and that checks numbers, not names].
- Names in the existing owner and review sets: MISSING. No script checks that the 906 capitalised-word rows of `owner_1000.tsv` (and the others) are names from an invented list. `check_invented_numbers.py:17` says it plainly: "Names stay the reviewer's job."
- The owner's real shop name and village: CHECK EXISTS, hash-based (`scripts/check_repo_guards.py:351`, BC-307). It covers those phrases only, not customers.
- Sealed and reserve sets (names must be invented): MISSING as a script. The sealed guide says "invented names only" (`docs/hudhud-sealed-set-guide.md`), and the owner's own-PC command prints counts only. Nothing scans the sealed file for real-name or phone shapes before sealing [UNVERIFIED: I read the guide and `hudhud_sets.sealed_records`; no name or phone rule found for the sealed path].

## 4. Git history exposure

- BC-077 shows history already held real numbers once and was rewritten (6 Nov 2026). Whether the rewrite reached every branch, tag, fork and GitHub's cached views is [UNVERIFIED].
- This clone is shallow (54 commits), so a full-history search for real names CANNOT be done here. It must be done on the owner's PC: a full clone (`git clone --mirror`), then a search of all revisions for the owner's own list of real customer names, numbers and shop words, with the list kept outside the repo and the output kept to counts. If a hit is found: rewrite and force-push, then ask GitHub support to purge cached views; rotate nothing else.
- Only hashes are used by the existing repo guard, so the real words never sit in the repository. Keep it that way.

## 5. The support-ticket ID in the public repo

- Pattern: the 15-digit Anthropic Support conversation ID (shown in the docs as "conversation ID" or "ticket"). It is not a name or number of a customer, but it links the owner's account to one support thread.
- Count at HEAD: 6 lines in 5 tracked files: `docs/ai-terms-check-30nov2026.md:94`, `docs/change-requests-30nov2026.md:170`, `docs/decisions-30nov2026.md:11`, `docs/decisions-01dec2026.md:31`, `docs/evidence-anthropic-fin-chat-30nov2026.md:4-5` (grep of tracked files, 1 Dec 2026).
- In history: 5 commits add or touch it (`git log -S`): 10ec8b3, 9c5ed07, 8a0e754, 35cf7d9 (as listed by the pickaxe), 51a0ca8. Removing it from HEAD does not remove it from history.
- Risk is low (support needs a login), but it adds nothing public and is a social-engineering handle.

## 6. What must never go to any AI or to the repo

- The owner's 50-situation file (`test-a-situations-50.tsv`, hash `68c4be6c...1efa` in `docs/test-a-quota-and-evaluator-30nov2026.md:160`): never uploaded, never in the repo. Controls: `.gitignore:41`, `scripts/hudhud_paths.py` refuses the file name in every data path, D35 says the push held no such file. Honest limit: Claude chose these 50 situations (line 157), so the situations are not secret from Claude; only the sentences are (line 164-165).
- The sealed Test A sentences and labels, the reserve set R, the shopkeepers' recordings and the owner's check log: owner's PC only. Controls: `.gitignore:39-43`, `hudhud_paths.py`, `hudhud_manifest.py --check` rule 3, `hudhud_claude_input_ledger.py` (counts only).
- "Hudhud" or the app's name to an outside AI ("Never" 11, `hudhud-master-plan-v1.md:30`), and the 50-situation tags file `docs/hudhud-k2-excluded-situations.txt` (`.gitignore:46`).
- A name check cannot protect a file once it has been pasted into an AI chat. That is a person's rule; nothing in the repo can detect it [UNVERIFIED for past sessions].

## 7. The model and its weights

- `sense.bin` ships inside the app. Its training text is the Claude-written bank with name placeholders, so it should hold no real customer name. If a real name entered the training pool, a small model can memorise it: that is a RISK, not a measured fact. No memorisation or canary test exists in the repo (grep for canary, membership, extraction found nothing).
- Mitigation already in the plan: the training pool takes only gate-passing rows, names as `{NAME}`, check-log content only as a class, owner and shopkeeper sentences are exam text only and never enter training (`docs/archive/training-data-plan-p1-30nov2026.md:114,198`, RS-05, RS-33). The planned student also uses a third-party embedding model [UNVERIFIED: its own data terms were not read in this review].
- Gap: the owner's dev sets are in the tracked tree and are used to tune rules (RS-01, "dev"), so a literal name there is tuning input, not training input. If a real name is found in them, remove it and retrain only if the rules were tuned to that name.

## 8. Risk table

| Risk | Severity | Existing control | Gap | Recommended fix |
|---|---|---|---|---|
| Real customer name or number in a tracked data file | critical | Phone check in CI; cycle gate refuses capital words for new rows; plan "Never" 4 | No name check on existing owner and review sets; script cannot tell invented from real | A name allow-list check: every capitalised word in the dev and review sets must be in a short invented-names list; owner reads any word not on it once |
| Real names, numbers or voice in sealed Test A, R or shopkeepers' recordings | critical | Kept outside repo (`.gitignore`, `hudhud_paths.py`, manifest rule 3); guide says invented names only | No phone or name scan before sealing; consent not yet recorded (RS-05, RS-33 "verify"); recordings are biometric-like | Run a phone/name-shape scan on the sealed file on the owner's PC before the hash is written; record written consent; delete the audio after transcription |
| Full git history still holding real names or numbers | critical | BC-077 rewrite on 6 Nov; hash-based shop guard | Clone is shallow; no full-history check done; fork and cache exposure unknown | On the owner's PC: full mirror clone, search all revisions with a private word list, counts only; purge if any hit |
| Owner's check log or screen photos shared with an AI | medium | Field-test guide rule; `hudhud_checklog.py` masks names and numbers; RS-04 rejected | Masking is "a safety net, not proof" (guide); a name that is an everyday word stays | Owner redacts names by hand before sharing; Claude reads the rows file only on the owner's PC |
| Owner's 50-situation file or sealed sentences sent to an AI | medium | `.gitignore`, path refusal, ledger, hash-only records | Claude already knows the 50 situations (chosen by Claude); nothing detects a paste into chat | Keep the firewall; new reserve situations written by the owner and second person (as planned); never paste either file |
| Model memorises a name | medium | Placeholders; pool limited to gate-passing rows; real text is exam-only | No canary or memorisation test; the embedding model's terms unread | Add a canary: insert three invented unusual names in a test pool, retrain, confirm the model never returns them; read the embedding model's terms |
| Support-ticket ID in public repo and history | low | None | Present in 6 lines of 5 files and 5 commits | Replace with the last 4 digits in the docs; keep the full ID in the owner's private notes; history rewrite only if the owner wants (low value) |
| Claude-input rows carrying a real name via a "human" label token | low | Ledger refuses sealed/R overlap; declared tokens are not trusted | Tokens are typed by the writer (`claude-input-rows-30nov2026.md:44-46`) | Owner reads rows that declare a non-Claude label basis before any training run (already planned) |
| No standing privacy review | low | This file | Was missing (`g0-freeze-30nov2026.md:94`) | Re-run before each G-gate; list the result in the model card |
