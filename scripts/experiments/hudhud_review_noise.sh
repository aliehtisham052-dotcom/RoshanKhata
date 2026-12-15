#!/usr/bin/env bash
# Reshuffle noise of today's own bank (training window 2 prep, D15-14): compiles the engine as scripts/hudhud_baseline.sh does,
# with HudhudBaseline.kt and HudhudReviewNoise.kt, learns the repository's bank.tsv again (unchanged) under other 15-seed
# ensembles and single seeds, and writes one rows file per model; then scores them against the review sets' gold readings
# (scripts/hudhud_review_gold.py noise). Measure only: writes only to NOISE_WORK (default build/hudhud-review-noise).
#
#   scripts/experiments/hudhud_review_noise.sh [--ensembles 1000,2000,...] [--seeds 313,...,327]
# Defaults: ensembles 1000..20000 (step 1000), seeds 313..327. About 45 s a model on 2 cores.
set -u -o pipefail
HERE=$(cd "$(dirname "$0")" && pwd)
ROOT=$(cd "$HERE/../.." && pwd)
H="$ROOT/scripts/shared_harness"
LIB=${KOTLIN_LIB:-/opt/gradle/lib}
WORK=${NOISE_WORK:-$ROOT/build/hudhud-review-noise}
LOCK=${HARNESS_LOCK:-/tmp/harness.lock}
MAIN=shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/data
TESTS=shared/src/jvmSharedTest/kotlin/com/innovation313/roshankhata/data
cd "$ROOT" || exit 2
ensembles=$(seq -s, 1000 1000 20000) seeds=$(seq -s, 313 327)
while [ $# -gt 0 ]; do
  case "$1" in
    --ensembles) ensembles="$2"; shift 2 ;;
    --seeds) seeds="$2"; shift 2 ;;
    *) echo "unknown option at argument (not shown)"; exit 2 ;;
  esac
done
jar() { local j; j=$(ls "$LIB"/$1 2>/dev/null | head -1); [ -n "$j" ] || { echo "No $1 in $LIB" >&2; exit 2; }; echo "$j"; }
COMPILER="$(jar 'kotlin-compiler-embeddable-*.jar'):$(jar 'kotlin-stdlib-[0-9]*.jar'):$(jar 'kotlin-reflect-*.jar'):$(jar 'kotlin-script-runtime-*.jar'):$(jar 'trove4j-*.jar'):$(jar 'annotations-*.jar'):$(jar 'kotlinx-coroutines-core-jvm-*.jar')"
RUNTIME="$(jar 'kotlin-stdlib-[0-9]*.jar'):$(jar 'kotlinx-coroutines-core-jvm-*.jar'):$(jar 'junit-4*.jar')"
engine=$(ls "$MAIN"/Hudhud*.kt; grep -v '^\s*#' "$H/deps.txt" | grep -v '^\s*$')
helpers="$TESTS/HudhudStages.kt $TESTS/HudhudRealPages.kt $TESTS/HudhudShown.kt $TESTS/HudhudEntities.kt $TESTS/HudhudModelTest.kt"
mkdir -p "$WORK"
(
  flock 9
  rm -rf "$WORK/classes" "$WORK/gen"
  python3 "$H/gen_w.py" "$WORK/gen/W.kt" || exit 2
  # shellcheck disable=SC2086
  java -Xmx3g -cp "$COMPILER" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -cp "$RUNTIME" -d "$WORK/classes" \
    $engine "$H"/stubs/*.kt "$WORK/gen/W.kt" $helpers "$H/HudhudBaseline.kt" "$HERE/HudhudReviewNoise.kt" > "$WORK/clog.txt" 2>&1
) 9>"$LOCK" || { grep -E "error:" "$WORK/clog.txt" | head -20; echo "COMPILE FAILED (whole log: $WORK/clog.txt)" >&2; exit 3; }
(cd "$ROOT/shared" && java -Xmx2g -Dstdout.encoding=UTF-8 \
  -cp "$WORK/classes:$ROOT/shared/src/jvmSharedTest/resources:$RUNTIME:$(jar 'hamcrest-core-*.jar')" \
  com.innovation313.roshankhata.data.HudhudReviewNoise --out "$WORK/rows" --ensembles "$ensembles" --seeds "$seeds") || exit 3
exec python3 -I "$ROOT/scripts/hudhud_review_gold.py" noise --rows "$WORK/rows"
