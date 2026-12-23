#!/usr/bin/env bash
# The native layer's test on a computer: builds llama.cpp and engine.cpp for this machine, makes two small random models and runs
# engine_test on both. Used by .github/workflows/model-test.yml before the APK is built.   run.sh LLAMA_DIR WORK_DIR
set -euo pipefail
HERE=$(cd "$(dirname "$0")" && pwd); LLAMA=$(cd "$1" && pwd); mkdir -p "$2"; WORK=$(cd "$2" && pwd)
cmake -S "$HERE" -B "$WORK/build" -DLLAMA_DIR="$LLAMA" -DCMAKE_BUILD_TYPE=Release ${CMAKE_MORE:-}
cmake --build "$WORK/build" -j "$(nproc)" --target engine_test
python3 -I "$HERE/../tools/prepare.py" "$WORK/prepared"
for arch in qwen3 qwen35; do
  PYTHONPATH="$LLAMA/gguf-py" python3 "$HERE/make_random_model.py" "$LLAMA" $arch "$WORK/random-$arch.gguf"
  "$WORK/build/bin/engine_test" "$WORK/build/bin" "$WORK/random-$arch.gguf" "$WORK/prepared/assets" 2
done
