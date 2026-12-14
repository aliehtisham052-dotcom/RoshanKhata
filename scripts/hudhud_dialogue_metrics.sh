#!/usr/bin/env bash
# Hudhud's multi-turn dialogue metrics (Marhala 6, 14 Dec 2026). REPORT ONLY: compiles the plain-Kotlin engine with the shared harness's
# method (lesson 93) plus scripts/shared_harness/HudhudDialogueMetrics.kt, plays every scenario of a scenario file through
# HudhudDialogue.read with a fixed clock, and prints markdown to stdout: turn accuracy, task success per scenario (every turn right),
# and the wrong-money count (side / amount / person / a draft nobody said), which must be 0. Writes nothing of the repository: only
# build/hudhud-dialogue (git-ignored); the shipped sense.bin is only read. The gate that fails a run is HudhudDialogueScenarioTest.
#
#   scripts/hudhud_dialogue_metrics.sh [scenarios.tsv] [--all]
#       default file scripts/experiments/dialogue/scenarios.tsv (variants.tsv beside it); --all prints every turn, not only misses
#
# Needs what scripts/shared_harness/README.md needs. The compile queues behind the harness lock (HARNESS_LOCK).
set -u -o pipefail
HERE=$(cd "$(dirname "$0")" && pwd)
ROOT=$(cd "$HERE/.." && pwd)
H="$HERE/shared_harness"
LIB=${KOTLIN_LIB:-/opt/gradle/lib}
WORK=${DIALOGUE_WORK:-$ROOT/build/hudhud-dialogue}
LOCK=${HARNESS_LOCK:-/tmp/harness.lock}
MAIN=shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/data
TESTS=shared/src/jvmSharedTest/kotlin/com/innovation313/roshankhata/data

# A scenario file given from anywhere: made absolute before the work moves to the repository root.
args=()
for a in "$@"; do case "$a" in --*) args+=("$a") ;; *) args+=("$(realpath -m "$a")") ;; esac; done
set -- "${args[@]+"${args[@]}"}"
cd "$ROOT" || exit 2

jar() { local j; j=$(ls "$LIB"/$1 2>/dev/null | head -1); [ -n "$j" ] || { echo "No $1 in $LIB" >&2; exit 2; }; echo "$j"; }
COMPILER="$(jar 'kotlin-compiler-embeddable-*.jar'):$(jar 'kotlin-stdlib-[0-9]*.jar'):$(jar 'kotlin-reflect-*.jar'):$(jar 'kotlin-script-runtime-*.jar'):$(jar 'trove4j-*.jar'):$(jar 'annotations-*.jar'):$(jar 'kotlinx-coroutines-core-jvm-*.jar')"
RUNTIME="$(jar 'kotlin-stdlib-[0-9]*.jar'):$(jar 'kotlinx-coroutines-core-jvm-*.jar'):$(jar 'junit-4*.jar')"

engine=$(ls "$MAIN"/Hudhud*.kt; grep -v '^\s*#' "$H/deps.txt" | grep -v '^\s*$')
# Only the test-side helpers the runner reads: the shipped model's reader, the real pages, the scenario player.
helpers="$TESTS/HudhudModelTest.kt $TESTS/HudhudRealPages.kt $TESTS/HudhudDialogueScenarios.kt"

mkdir -p "$WORK"
(
  flock 9
  rm -rf "$WORK/classes" "$WORK/gen"
  python3 "$H/gen_w.py" "$WORK/gen/W.kt" || exit 2
  java -Xmx3g -cp "$COMPILER" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -cp "$RUNTIME" -d "$WORK/classes" \
    $engine "$H"/stubs/*.kt "$WORK/gen/W.kt" $helpers "$H/HudhudDialogueMetrics.kt" > "$WORK/clog.txt" 2>&1
) 9>"$LOCK" || { grep -E "error:" "$WORK/clog.txt" | head -20; echo "COMPILE FAILED (whole log: $WORK/clog.txt)" >&2; exit 3; }

cd "$ROOT/shared" || exit 2
exec java -Xmx2g -Dstdout.encoding=UTF-8 -cp "$WORK/classes:$ROOT/shared/src/jvmSharedTest/resources:$RUNTIME" \
  com.innovation313.roshankhata.data.HudhudDialogueMetrics "$@"
