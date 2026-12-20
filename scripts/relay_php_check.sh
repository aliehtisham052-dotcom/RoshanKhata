#!/usr/bin/env bash
# The hosting relay (web/relay, PHP) answers the way the app expects (BC-1570 b). Same lines as relays.yml's PHP job: lint the file, start
# PHP's own server on a free local port with a temporary store, run scripts/test_relay.py against it, stop the server, remove the store.
# Needs php and python3 (the gate marks the step SKIPPED when php is not installed). The Cloudflare Worker and Supabase's function need
# their own runtimes and are NOT run here (the gate's closing reminder names them). Run from the repository root.
set -euo pipefail
cd "$(dirname "$0")/.."
php -l web/relay/index.php
S=$(mktemp -d); PID=""
trap '[ -n "$PID" ] && kill "$PID" 2>/dev/null; rm -rf "$S"' EXIT
PORT=$(python3 -c 'import socket; s=socket.socket(); s.bind(("127.0.0.1",0)); print(s.getsockname()[1])')
# WARIS_DAY_MS: the heirs' DAY made 2 s here so one check waits a real wait (tests only; never from a request).
RK_RELAY_DATA=$S WARIS_DAY_MS=2000 php -S 127.0.0.1:"$PORT" web/relay/index.php > "$S/php.log" 2>&1 &
PID=$!
up=0
for _ in $(seq 1 40); do
  if python3 - "$PORT" <<'P'
import sys, urllib.request
try:
    urllib.request.urlopen(f"http://127.0.0.1:{sys.argv[1]}/r/v1/health", timeout=1).read()
except Exception:
    sys.exit(1)
P
  then up=1; break; fi
  sleep 0.3
done
[ "$up" = 1 ] || { echo "the PHP relay did not answer on port $PORT"; tail -5 "$S/php.log"; exit 1; }
python3 scripts/test_relay.py "http://127.0.0.1:$PORT/r"
