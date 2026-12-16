#!/usr/bin/env bash
# The sense-dependent test suite against a CANDIDATE sense (BC-1396, 16 Dec 2026): every test class scripts/shared_harness/run.sh
# runs (every jvmShared Hudhud/Voice test and the listed desktop ones), run with the candidate's sense.bin as the app's asset and
# the candidate bank first on the class path. It compiles nothing: it takes the classes the cycle (or the harness) already
# compiled from the same file lists. Writes only <out>/root (a folder of links) and the JUnit output file.
#
#   scripts/shared_harness/sense_suite.sh --classes DIR --sense FILE --out DIR [--res DIR] [--junit FILE]
#
# --classes: compiled classes of engine + tests (the harness's build/shared-harness/classes, or the cycle's DIR/classes)
# --sense:   the candidate sense.bin;  --res: a folder whose hudhud/bank.tsv is the candidate bank (default: the repository's)
# --out:     the cycle's folder; --junit: the JUnit output (default <out>/junit.txt)
# Exit: the JUnit exit code (0 all passed), 2 usage.
set -u -o pipefail
HERE=$(cd "$(dirname "$0")" && pwd)
ROOT=$(cd "$HERE/../.." && pwd)
LIB=${KOTLIN_LIB:-/opt/gradle/lib}
classes="" sense="" out="" res="" junit=""
while [ $# -gt 0 ]; do
  case "$1" in
    --classes) classes=$(realpath -m "$2"); shift 2 ;;
    --sense) sense=$(realpath -m "$2"); shift 2 ;;
    --out) out=$(realpath -m "$2"); shift 2 ;;
    --res) res=$(realpath -m "$2"); shift 2 ;;
    --junit) junit=$(realpath -m "$2"); shift 2 ;;
    *) echo "unknown option"; exit 2 ;;
  esac
done
[ -d "$classes" ] && [ -f "$sense" ] && [ -n "$out" ] || { echo "--classes DIR, --sense FILE and --out DIR are needed"; exit 2; }
[ -n "$junit" ] || junit="$out/junit.txt"
jar() { local j; j=$(ls "$LIB"/$1 2>/dev/null | head -1); [ -n "$j" ] || { echo "No $1 in $LIB" >&2; exit 2; }; echo "$j"; }
RUNTIME="$(jar 'kotlin-stdlib-[0-9]*.jar'):$(jar 'kotlinx-coroutines-core-jvm-*.jar'):$(jar 'junit-4*.jar'):$(jar 'hamcrest-core-*.jar')"

# A folder that looks like the repository to the tests: every entry of the repository linked, except that
# app/src/main/assets/hudhud/sense.bin is the candidate's and shared/ is a real folder (the tests find the root by walking up
# from their working folder, and a link would be resolved to the real one). Nothing of the repository is written.
fake="$out/root"
rm -rf "$fake"
src="$ROOT" dst="$fake"
mkdir -p "$dst"
IFS=/ read -ra parts <<< "app/src/main/assets/hudhud"
for part in "${parts[@]}"; do
  for e in $(ls -A "$src"); do
    [ "$e" = "$part" ] && continue
    [ "$src" = "$ROOT" ] && case "$e" in .git|build|shared) continue ;; esac
    ln -s "$src/$e" "$dst/$e"
  done
  src="$src/$part"; dst="$dst/$part"; mkdir -p "$dst"
done
for e in $(ls -A "$ROOT/app/src/main/assets/hudhud"); do [ "$e" = sense.bin ] || ln -s "$ROOT/app/src/main/assets/hudhud/$e" "$dst/$e"; done
cp "$sense" "$dst/sense.bin"
mkdir -p "$fake/shared"
for e in $(ls -A "$ROOT/shared"); do case "$e" in build|.gradle) ;; *) ln -s "$ROOT/shared/$e" "$fake/shared/$e" ;; esac; done

CP="$classes:${res:+$res:}$ROOT/shared/src/jvmSharedTest/resources:$RUNTIME"
# shellcheck disable=SC2046
(cd "$fake/shared" && java -Xmx2g -Dstdout.encoding=UTF-8 -cp "$CP" org.junit.runner.JUnitCore \
  $(bash "$HERE/run.sh" --print-classes) > "$junit" 2>&1)
rc=$?
grep -E "^OK|^Tests run|^FAILURES" "$junit" | sed 's/^/  /'
exit $rc
