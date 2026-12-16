#!/usr/bin/env bash
# Hudhud's training cycle as ONE reviewed command (plan v1, "the training cycle (ten steps)", Marhala 8; 26 Nov 2026).
# docs/hudhud-training-cycle.md says what each step and gate means; scripts/hudhud_cycle.py's header says the SHIP rule.
#
#   scripts/hudhud_cycle.sh --additions FILE                 # gate, learn, measure, compare, calibrate, verdict (~40 min, 2 cores)
#   scripts/hudhud_cycle.sh --additions FILE --apply         # the same, then write the bank, sense.bin and the manifest if SHIP
#   scripts/hudhud_cycle.sh --self-test                      # the cycle's own checks, no Java, no training (seconds)
# Options: --sealed DIR (the owner's sealed set, outside the repository: near-duplicates are refused, never shown), --reserve DIR
# (the reserve R, likewise), --generative DIR (the generative reserve's training files, D25): each is passed to EVERY step that
# takes it (the gate: --sealed, --reserve; the D25 ledger check: all three). At least one of --sealed and --reserve is needed
# (--generative alone does not count: the gate never reads it; review L7, 1 Dec 2026): a run with neither prints "NOT CHECKED"
# and stops (exit 2) unless --allow-no-protected says plainly that the firewall was not checked (passed to the ledger check too).
# An unknown option is said by its position only, never echoed (it may be a mistyped path or a pasted sentence). --next-key (recipe 3: the measured sets' sentences leave the bank, scripts/gen_hudhud_bank.py), --others
# 1000,2000 (the two other 15-seed ensembles, lesson 163), --no-calibrate (fast; can never SHIP), --allow-word W, --out DIR (under build/),
# --review-rule w1|w2|w3 (the review sets' and, from w2, the owner lists' part of rule 4, scripts/hudhud_cycle.py header: w1 the -12,
# the default; w2 training window 2's gold-scored rule with the measured noise bound, D15-14/15, now also on the owner lists and the
# money-reading rule on owner and held-out rows, BC-1261; w3 training window 3's rule, D15-16, bounds measured as pairs of
# re-learnings, churn lists, and the paired mean over ten ensembles - give it explicitly for every window 3 run). Under w3 --others
# defaults to the ten ensembles 1000,2000,...,10000 (the paired mean needs all ten; the per-ensemble rules judge 313, 1000, 2000).
#
# Writes only DIR (default build/hudhud-cycle, git-ignored) until --apply; --apply writes nothing unless the verdict is SHIP, and
# the verdict is never SHIP unless the whole sense-dependent test suite (every test class the shared harness runs, ~2,000 tests)
# passed against the candidate sense (BC-1396; step 9b, DIR/junit.txt; each failing test is a NO-SHIP reason, class and method only).
# The run's record is DIR/cycle-manifest.tsv (the data manifest v3 of a cycle: every input and output with its SHA-256).
# Exit: 0 SHIP, 1 NO-SHIP (or a gate refused), 2 usage, 3 a compile or a step failed.
set -u -o pipefail
HERE=$(cd "$(dirname "$0")" && pwd)
ROOT=$(cd "$HERE/.." && pwd)
H="$HERE/shared_harness"
LIB=${KOTLIN_LIB:-/opt/gradle/lib}
LOCK=${HARNESS_LOCK:-/tmp/harness.lock}
MAIN=shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/data
TESTS=shared/src/jvmSharedTest/kotlin/com/innovation313/roshankhata/data
cd "$ROOT" || exit 2

if [ "${1:-}" = "--self-test" ]; then
  started=$SECONDS
  rc=0
  # One folder per run (2 Dec 2026): concurrent self-tests shared build/hudhud-cycle-test and /tmp/<test>.out and broke
  # each other (FileNotFoundError on bank.tsv). Both are removed when this run ends.
  export HUDHUD_TEST_RUN="-$$"
  logs=$(mktemp -d)
  trap 'rm -rf "$logs" "$ROOT"/build/hudhud-*-test-$$ "$ROOT/build/hudhud-cycle-test-ledger-$$"' EXIT
  python3 -I scripts/test_hudhud_cycle.py 2>&1 | tail -3 | sed 's/^/  /'; [ "${PIPESTATUS[0]}" = 0 ] || rc=1
  python3 -I scripts/hudhud_pairs.py --self-test || rc=1
  python3 -I scripts/test_gen_hudhud_bank.py 2>&1 | tail -1 | sed 's/^/  gen_hudhud_bank tests: /'; [ "${PIPESTATUS[0]}" = 0 ] || rc=1
  python3 -I scripts/hudhud_cycle.py ledger-check || rc=1
  # the rest of the P0 tooling's tests (1 Dec 2026): every one of them runs here, so CI sees them (Strings workflow)
  for t in test_hudhud_claude_input_ledger test_hudhud_cycle_hardening test_hudhud_leak_hardening test_hudhud_review_fixes test_hudhud_prefilter \
           test_hudhud_testa_eval test_hudhud_seed_report test_hudhud_version_parts test_hudhud_bank_relabel_check test_ci_junit_summary \
           test_hudhud_predictions test_hudhud_frontdoor_stress test_hudhud_group_eval test_hudhud_train_pilot test_ci_isolated_python_packages test_shared_harness_lists \
           test_hudhud_g0 test_hudhud_freeze_check test_hudhud_review_gold; do
    python3 -I "scripts/$t.py" > "$logs/$t.out" 2>&1 || { echo "  $t FAILED"; tail -5 "$logs/$t.out" | sed 's/^/    /'; rc=1; }
  done
  for t in hudhud_k2_generate hudhud_k2_noise hudhud_token_report; do
    python3 -I "scripts/$t.py" --self-test > "$logs/$t.out" 2>&1 || { echo "  $t self-test FAILED"; tail -5 "$logs/$t.out" | sed 's/^/    /'; rc=1; }
  done
  for f in HudhudCycle.kt HudhudBaseline.kt; do [ -f "$H/$f" ] || { echo "MISSING: $H/$f"; rc=1; }; done
  grep -q 'sink: RowSink' "$H/HudhudBaseline.kt" || { echo "HudhudBaseline.pass has no row sink: the miss lists cannot be compared"; rc=1; }
  bash -n "$0" || rc=1
  echo "hudhud cycle self-test $([ $rc = 0 ] && echo OK || echo FAILED) ($((SECONDS - started)) s)"
  exit $rc
fi

additions="" out="$ROOT/build/hudhud-cycle" others="1000,2000" others_given=0 calibrate=1 apply=0 gateargs=() ledgerargs=() protected=0 allow_none=0
verdictargs=() review_rule=w1
pos=0 nargs=$#
while [ $# -gt 0 ]; do
  pos=$((nargs - $# + 1))
  case "$1" in
    --additions) additions=$(realpath -m "$2"); shift 2 ;;
    --out) out=$(realpath -m "$2"); shift 2 ;;
    --others) others="$2"; others_given=1; shift 2 ;;
    --no-calibrate) calibrate=0; shift ;;
    --apply) apply=1; shift ;;
    --next-key) gateargs+=(--next-key); shift ;;
    --sealed|--reserve)
      [ $# -ge 2 ] || { echo "$1 needs a folder"; exit 2; }
      gateargs+=("$1" "$(realpath -m "$2")"); ledgerargs+=("$1" "$(realpath -m "$2")"); protected=1; shift 2 ;;
    --generative)
      [ $# -ge 2 ] || { echo "$1 needs a folder"; exit 2; }
      ledgerargs+=(--generative "$(realpath -m "$2")"); shift 2 ;;
    --allow-no-protected) allow_none=1; ledgerargs+=(--allow-no-protected); shift ;;
    --allow-word) gateargs+=(--allow-word "$2"); shift 2 ;;
    --review-rule)
      case "${2:-}" in w1|w2|w3) review_rule="$2"; verdictargs=(--review-rule "$2"); shift 2 ;; *) echo "--review-rule needs w1, w2 or w3"; exit 2 ;; esac ;;
    *) echo "unknown option at argument $pos (not shown; see the header of scripts/hudhud_cycle.sh)"; exit 2 ;;
  esac
done
[ -n "$additions" ] && [ -f "$additions" ] || { echo "--additions FILE is needed (an empty file means: no change)"; exit 2; }
# D15-16: the window 3 paired mean is taken over the ten ensembles 1000..10000 (candidate and base each); w3 measures them unless told.
[ "$review_rule" = w3 ] && [ $others_given = 0 ] && others=$(seq -s, 1000 1000 10000)
# Fix 2 (1 Dec 2026): a run against no protected set is said, never silent.
if [ $protected = 0 ]; then
  echo "NOT CHECKED: no --sealed or --reserve folder was given (--generative alone is not enough): the additions were NOT"
  echo "leak-checked against the protected sets (sealed Test A, reserve R)."
  if [ $allow_none = 0 ]; then
    echo "Stopped: give the folders, or --allow-no-protected to run without that check on purpose."
    exit 2
  fi
  echo "--allow-no-protected: going on without the protected-set check (said in the gate's report too)."
fi
started=$SECONDS
step() { echo; echo "== [$((SECONDS - started)) s] $*"; }
mkdir -p "$out"

step "steps 3-4: the quality gate and the candidate bank ($out)"
python3 -I scripts/hudhud_cycle.py gate --additions "$additions" --out "$out" "${gateargs[@]+"${gateargs[@]}"}"
g=$?
if [ $g = 3 ] || [ $g = 1 ]; then
  step "step 10: the verdict"
  python3 -I scripts/hudhud_cycle.py verdict --out "$out" "${verdictargs[@]+"${verdictargs[@]}"}"
  echo "cycle ended in $((SECONDS - started)) s; the repository was not touched"
  exit 1
fi
[ $g = 0 ] || exit 3
recipe=$(python3 -I -c "import json,sys; print(json.load(open(sys.argv[1]))['recipe'])" "$out/gate.json")

# D25 (a)(b)(c): a cycle that carries Claude-input rows is refused unless the ledger check passes AGAINST the sealed, reserve
# and generative folders given (--sealed, --reserve, --generative; all outside the repository). Without them it cannot pass.
if [ "$(python3 -I scripts/hudhud_cycle.py claude-input-count --out "$out")" != 0 ]; then
  step "D25 ledger check: Claude-input rows against the sealed, reserve and generative files"
  python3 -I scripts/hudhud_claude_input_ledger.py --check --additions "$additions" "${ledgerargs[@]+"${ledgerargs[@]}"}" || {
    echo "the Claude-input ledger check failed; the repository was not touched"; exit 1; }
fi

jar() { local j; j=$(ls "$LIB"/$1 2>/dev/null | head -1); [ -n "$j" ] || { echo "No $1 in $LIB" >&2; exit 2; }; echo "$j"; }
COMPILER="$(jar 'kotlin-compiler-embeddable-*.jar'):$(jar 'kotlin-stdlib-[0-9]*.jar'):$(jar 'kotlin-reflect-*.jar'):$(jar 'kotlin-script-runtime-*.jar'):$(jar 'trove4j-*.jar'):$(jar 'annotations-*.jar'):$(jar 'kotlinx-coroutines-core-jvm-*.jar')"
RUNTIME="$(jar 'kotlin-stdlib-[0-9]*.jar'):$(jar 'kotlinx-coroutines-core-jvm-*.jar'):$(jar 'junit-4*.jar'):$(jar 'hamcrest-core-*.jar')"
# BC-1396: the SAME file lists the shared harness compiles and runs (jvmShared Hudhud/Voice tests and the listed desktop ones), so the
# one compile below also serves the full sense-dependent test suite of step 9b (no second compile).
engine=$(bash "$H/run.sh" --print-engine) && tests=$(bash "$H/run.sh" --print-tests) || { echo "the harness lists are wrong (scripts/shared_harness/run.sh --lists-only)"; exit 2; }

python3 -I scripts/hudhud_cycle.py g0-check || { echo "stopped before learning; the repository was not touched"; exit 2; }
step "compiling the engine, its tests and the cycle's runner (shared harness, lesson 93)"
(
  flock 9
  rm -rf "$out/classes" "$out/gen"
  python3 "$H/gen_w.py" "$out/gen/W.kt" || exit 2
  # shellcheck disable=SC2086
  java -Xmx3g -cp "$COMPILER" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -cp "$RUNTIME" -d "$out/classes" \
    $engine "$H"/stubs/*.kt "$out/gen/W.kt" $tests "$H/HudhudBaseline.kt" "$H/HudhudCycle.kt" > "$out/clog.txt" 2>&1
) 9>"$LOCK" || { grep -E "error:" "$out/clog.txt" | head -20; echo "COMPILE FAILED (whole log: $out/clog.txt)"; exit 3; }

# The tests of step 9b see a folder that looks like the repository (shared_harness/sense_suite.sh builds it in DIR/root: the
# candidate's sense.bin as the app's asset, everything else the repository's); the candidate bank comes first on the class path.
fake="$out/root"
CP="$out/classes:$out/res:$ROOT/shared/src/jvmSharedTest/resources:$RUNTIME"

step "steps 6-7: learn the candidate (seeds 313..327) and both banks under the ensembles $others; read every set with each"
(cd "$ROOT/shared" && java -Xmx3g -Dstdout.encoding=UTF-8 -cp "$CP" com.innovation313.roshankhata.data.HudhudCycle \
  --base-bank "$ROOT/shared/src/jvmSharedTest/resources/hudhud/bank.tsv" --cand-bank "$out/res/hudhud/bank.tsv" \
  --base-sense "$ROOT/app/src/main/assets/hudhud/sense.bin" --out "$out" --others "$others") || { echo "the measuring step failed"; exit 3; }

step "step 9a: the old and new miss lists, sentence by sentence (comm)"
mkdir -p "$out/compare"
for rows in "$out"/rows-candidate-*.tsv; do
  e=${rows##*-}; e=${e%.tsv}
  # a row is set, its key (one to three fields), right (1/0), the reading shown: keep set and key of the rows read wrong
  misses() { awk -F'\t' '$(NF-1) == 0 { s = $1; for (i = 2; i <= NF - 2; i++) s = s "\t" $i; print s }' "$1" | LC_ALL=C sort; }
  misses "$out/rows-base-$e.tsv" > "$out/compare/.base-miss"
  misses "$rows" > "$out/compare/.cand-miss"
  LC_ALL=C comm -13 "$out/compare/.base-miss" "$out/compare/.cand-miss" > "$out/compare/$e-lost.tsv"     # right before, wrong now
  LC_ALL=C comm -23 "$out/compare/.base-miss" "$out/compare/.cand-miss" > "$out/compare/$e-gained.tsv"   # wrong before, right now
  echo "  ensemble $e: $(wc -l < "$out/compare/$e-gained.tsv") rows gained, $(wc -l < "$out/compare/$e-lost.tsv") rows lost"
done
rm -f "$out/compare/.base-miss" "$out/compare/.cand-miss"

step "step 9b: EVERY sense-dependent shared test (the harness's whole suite) against the candidate bank and sense (BC-1396)"
# The whole suite scripts/shared_harness/run.sh runs, with the candidate sense.bin and bank; it includes the seed-safe guards and the
# byte-for-byte model test. Any failure is a NO-SHIP reason in verdict.md (class and method names only); --apply needs it clean.
bash "$H/sense_suite.sh" --classes "$out/classes" --sense "$out/sense-candidate.bin" --res "$out/res" --out "$out" --junit "$out/junit.txt"

rm -f "$out/calibration-summary.txt"
if [ $calibrate = 1 ]; then
  step "step 8: the certainty table and the thresholds again, on the candidate (hudhud_calibrate.sh, lesson 165)"
  CALIB_WORK="$out/calibrate" CALIB_RES="$out/res" CALIB_RUN_DIR="$fake/shared" \
    CALIB_FOLDS_ARGS="--src $out/src --bank $out/res/hudhud/bank.tsv --recipe $recipe" \
    bash scripts/hudhud_calibrate.sh > "$out/calibration.md" 2> "$out/calibration.log" || echo "  the calibration failed (see $out/calibration.log)"
  grep -E "^Recipe check|^Summary" "$out/calibration.md" | tee "$out/calibration-summary.txt" | sed 's/^/  /'
fi

step "the run's record: $out/cycle-manifest.tsv (data manifest v3 of this cycle)"
{
  printf 'item\tpath\tsha256\n'
  printf 'commit\t%s\t-\n' "$(git rev-parse HEAD 2>/dev/null || echo unknown)$(git diff --quiet 2>/dev/null || echo ' (working tree changed)')"
  printf 'recipe\t%s\t-\n' "$recipe"
  printf 'review-rule\t%s\t-\n' "$review_rule"
  printf 'seeds\tcandidate 313..327 prune 200; others %s (15 seeds each)\t-\n' "$others"
  printf 'claude-input-rows\t%s\t-\n' "$(python3 -I scripts/hudhud_cycle.py claude-input-count --out "$out")"
  # brief C11 / D28: one id per versioned part (model, guards, parser) and the unversioned group, from docs/hudhud-version-parts.tsv
  python3 -I scripts/hudhud_version_parts.py | while IFS=$'\t' read -r g h n; do printf 'version-%s\t%s files\t%s\n' "$g" "$n" "$h"; done
  for f in "$additions" "$ROOT/shared/src/jvmSharedTest/resources/hudhud/bank.tsv" "$out/res/hudhud/bank.tsv" \
           "$out/res/hudhud/heldout.tsv" "$ROOT/app/src/main/assets/hudhud/sense.bin" "$out/sense-candidate.bin" \
           "$out/figures.tsv" "$out/rows-rules.tsv" "$out/junit.txt" "$out/calibration.md"; do
    [ -f "$f" ] && printf '%s\t%s\t%s\n' "$(basename "$f")" "${f#"$ROOT/"}" "$(sha256sum "$f" | cut -d' ' -f1)"
  done
} > "$out/cycle-manifest.tsv"

step "step 10: the verdict"
python3 -I scripts/hudhud_cycle.py verdict --out "$out" "${verdictargs[@]+"${verdictargs[@]}"}"
v=$?
if [ $v != 0 ] || [ $apply = 0 ]; then
  echo "cycle ended in $((SECONDS - started)) s; the repository was not touched"
  exit $v
fi

step "--apply: the bank sources, the ledger, bank.tsv, sense.bin (the byte-for-byte path), the overlap list, the manifest"
python3 -I scripts/hudhud_cycle.py apply --out "$out" || exit 3
python3 scripts/gen_hudhud_bank.py || exit 3
cmp -s "$ROOT/shared/src/jvmSharedTest/resources/hudhud/bank.tsv" "$out/res/hudhud/bank.tsv" || { echo "the written bank is not the measured one"; exit 3; }
(cd "$ROOT/shared" && java -Xmx3g -cp "$CP" com.innovation313.roshankhata.data.HudhudModelTest \
  "$ROOT/shared/src/jvmSharedTest/resources/hudhud/bank.tsv" "$ROOT/app/src/main/assets/hudhud/sense.bin") || exit 3
cmp -s "$ROOT/app/src/main/assets/hudhud/sense.bin" "$out/sense-candidate.bin" || { echo "sense.bin is not the measured candidate"; exit 3; }
[ "$recipe" = 3 ] && { python3 scripts/hudhud_sets.py --write-overlap || exit 3; }
python3 scripts/hudhud_manifest.py || exit 3
python3 scripts/hudhud_sets.py --check > /dev/null && python3 scripts/gen_hudhud_bank.py --check > /dev/null && \
  python3 scripts/hudhud_manifest.py --check > /dev/null && python3 -I scripts/hudhud_cycle.py ledger-check || exit 3
python3 scripts/hudhud_model_card.py --out "$out/model-card.md" --name "Hudhud sense (cycle $(date +%Y-%m-%d))" > /dev/null || exit 3
echo "model card: $out/model-card.md; its lines from the repository:"
grep -iE "sha-?256|sense\.bin|bytes|bank|recipe|seed" "$out/model-card.md" | head -20 | sed 's/^/  /'
echo
echo "Applied in $((SECONDS - started)) s. Before the commit: scripts/shared_harness/run.sh; set the floors from $out/verdict.md;"
echo "decide every row of $out/compare/313-lost.tsv (promote or re-class, lesson 163); fill the card's [[MEASURED]] from $out."
