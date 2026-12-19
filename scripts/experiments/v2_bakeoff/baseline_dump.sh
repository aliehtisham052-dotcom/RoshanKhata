#!/usr/bin/env bash
# Contender 1 (BASELINE), the Kotlin side: compile the shared engine harness (same method as scripts/experiments/a0_dump.sh and
# scripts/hudhud_baseline.sh) with ExamBaselineDump.kt as main, then read the owner's exam sentences with the SHIPPED engine.
#   baseline_dump.sh CASES.tsv BOOK.tsv OUT.tsv        (CASES/BOOK come from baseline_inputs.py; OUT goes to contender_baseline.py)
# Needs Java 17+ and Gradle's lib folder (KOTLIN_LIB, default /opt/gradle/lib); on Windows use baseline_dump.bat (scripts/shared_harness/run_win.py, the Python launcher, BC-1454); this script's Git Bash branch is only a fallback. Reads sense.bin and the
# repo's engine sources only; sends nothing anywhere. Memory: KOTLIN_XMX (default 3g for the compile).
set -u -o pipefail
HERE=$(cd "$(dirname "$0")" && pwd); ROOT=$(cd "$HERE/../../.." && pwd); H="$ROOT/scripts/shared_harness"
LIB=${KOTLIN_LIB:-/opt/gradle/lib}; WORK=${BAKEOFF_WORK:-${TMPDIR:-/tmp}/v2_bakeoff_kotlin}
MAIN=shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/data
TESTS=shared/src/jvmSharedTest/kotlin/com/innovation313/roshankhata/data
[ $# -eq 3 ] || { echo "usage: baseline_dump.sh CASES.tsv BOOK.tsv OUT.tsv" >&2; exit 2; }
CASES=$(cd "$(dirname "$1")" && pwd)/$(basename "$1"); BOOK=$(cd "$(dirname "$2")" && pwd)/$(basename "$2")
OUT=$(cd "$(dirname "$3")" && pwd)/$(basename "$3")
SEP=:; case "$(uname -s)" in MINGW*|MSYS*|CYGWIN*) SEP=";";; esac
conv() { if [ "$SEP" = ";" ]; then cygpath -m "$1"; else echo "$1"; fi; }
cd "$ROOT" || exit 2
jar() { local j; j=$(ls "$LIB"/$1 2>/dev/null | head -1); [ -n "$j" ] || { echo "No $1 in $LIB (set KOTLIN_LIB to Gradle's lib folder)" >&2; exit 2; }; conv "$j"; }
COMPILER="$(jar 'kotlin-compiler-embeddable-*.jar')$SEP$(jar 'kotlin-stdlib-[0-9]*.jar')$SEP$(jar 'kotlin-reflect-*.jar')$SEP$(jar 'kotlin-script-runtime-*.jar')$SEP$(jar 'trove4j-*.jar')$SEP$(jar 'annotations-*.jar')$SEP$(jar 'kotlinx-coroutines-core-jvm-*.jar')"
RUNTIME="$(jar 'kotlin-stdlib-[0-9]*.jar')$SEP$(jar 'kotlinx-coroutines-core-jvm-*.jar')$SEP$(jar 'junit-4*.jar')"
engine=$(ls "$MAIN"/Hudhud*.kt; grep -v '^\s*#' "$H/deps.txt" | grep -v '^\s*$')
helpers="$TESTS/HudhudStages.kt $TESTS/HudhudRealPages.kt $TESTS/HudhudShown.kt $TESTS/HudhudEntities.kt $TESTS/HudhudModelTest.kt"
mkdir -p "$WORK"
PY=python3; command -v python3 >/dev/null 2>&1 || PY=python      # Git Bash on Windows has python, not python3
rm -rf "$WORK/classes" "$WORK/gen"
"$PY" "$H/gen_w.py" "$WORK/gen/W.kt" || exit 2
java -Xmx"${KOTLIN_XMX:-3g}" -cp "$COMPILER" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -cp "$RUNTIME" -d "$(conv "$WORK/classes")" \
  $engine "$H"/stubs/*.kt "$WORK/gen/W.kt" $helpers "$HERE/ExamBaselineDump.kt" > "$WORK/clog.txt" 2>&1 \
  || { grep -E "error:" "$WORK/clog.txt" | head -20; echo "COMPILE FAILED (see $WORK/clog.txt)" >&2; exit 3; }
cd "$ROOT/shared" || exit 2
exec java -Xmx2g -Dstdout.encoding=UTF-8 -Dfile.encoding=UTF-8 -cp "$(conv "$WORK/classes")$SEP$(conv "$ROOT/shared/src/jvmSharedTest/resources")$SEP$RUNTIME$SEP$(jar 'hamcrest-core-*.jar')" \
  com.innovation313.roshankhata.data.ExamBaselineDump "$(conv "$CASES")" "$(conv "$BOOK")" "$(conv "$OUT")"
