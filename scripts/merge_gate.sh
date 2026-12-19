#!/usr/bin/env bash
# The local merge gate: every python/bash check of CI's Strings job (read from .github/workflows/strings.yml), plus
# patch_gates.py --check and the register's trailing newline. BC-1455. Options: --fast --list --timeout N.
# The work is in scripts/merge_gate_steps.py (standard library only).
set -u
cd "$(dirname "$0")/.." || exit 2
exec python3 -I scripts/merge_gate_steps.py "$@"
