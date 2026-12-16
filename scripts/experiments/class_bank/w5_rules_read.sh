#!/bin/bash
# w5_rules_read.sh <pool file (5 columns)> <out.tsv>: compiles the engine (as hudhud_baseline.sh does, no test helpers) with
# W5RulesRead.kt and reads every row of the pool by the rules alone (no sense). Used by w5_qc.py --rules. Reads no other data file.
set -e
IN=$(readlink -f "$1"); OUT=$(readlink -f "$(dirname "$2")")/$(basename "$2")
R=$(cd "$(dirname "$0")/../../.." && pwd); cd "$R"
O=${W5_RULES_WORK:-$R/build/w5-rules}
L=/opt/gradle/lib; j(){ ls $L/$1 | head -1; }
RT="$(j 'kotlin-stdlib-[0-9]*.jar'):$(j 'kotlinx-coroutines-core-jvm-*.jar')"
CMP="$(j 'kotlin-compiler-embeddable-*.jar'):$(j 'kotlin-stdlib-[0-9]*.jar'):$(j 'kotlin-reflect-*.jar'):$(j 'kotlin-script-runtime-*.jar'):$(j 'trove4j-*.jar'):$(j 'annotations-*.jar'):$(j 'kotlinx-coroutines-core-jvm-*.jar')"
MAIN=shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/data
H=scripts/shared_harness
engine=$(ls "$MAIN"/Hudhud*.kt; grep -v '^\s*#' $H/deps.txt | grep -v '^\s*$')
STAMP=$(cat $engine scripts/experiments/class_bank/W5RulesRead.kt | sha256sum | cut -c1-16)
if [ ! -f "$O/classes/.stamp-$STAMP" ]; then
  rm -rf "$O/classes"; mkdir -p "$O/gen" "$O/classes"
  python3 $H/gen_w.py "$O/gen/W.kt"
  unset JAVA_TOOL_OPTIONS
  java -Xmx3g -cp "$CMP" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -cp "$RT" -d "$O/classes" \
    $engine $H/stubs/*.kt "$O/gen/W.kt" scripts/experiments/class_bank/W5RulesRead.kt > "$O/clog.txt" 2>&1 \
    || { grep -m5 error: "$O/clog.txt"; exit 3; }
  touch "$O/classes/.stamp-$STAMP"
fi
cd "$R/shared" && java -Xmx2g -Dstdout.encoding=UTF-8 -cp "$O/classes:$R/shared/src/jvmSharedTest/resources:$RT" \
  com.innovation313.roshankhata.data.W5RulesRead "$IN" "$OUT" 2>&1 | grep -v "Picked up" | tail -3
echo "rules reading written: $OUT"
