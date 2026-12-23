#!/usr/bin/env bash
# The hosting relay (web/relay, PHP) answers the way the app expects (BC-1570 b). Same lines as relays.yml's PHP job: lint the file, start
# PHP's own server on a free local port with a temporary store, run scripts/test_relay.py against it, stop the server, remove the store.
# Needs php and python3 (the gate marks the step SKIPPED when php is not installed). The Cloudflare Worker and Supabase's function need
# their own runtimes and are NOT run here (the gate's closing reminder names them). Run from the repository root.
set -euo pipefail
cd "$(dirname "$0")/.."
php -l web/relay/index.php
S=$(mktemp -d); PID=""
stop() { [ -n "$PID" ] && kill "$PID" 2>/dev/null; wait "$PID" 2>/dev/null || true; PID=""; }
trap 'stop; rm -rf "$S"' EXIT
# serve <store> [NAME=value ...]: the relay on a free port, answering.
serve() {
local D=$1; shift
PORT=$(python3 -c 'import socket; s=socket.socket(); s.bind(("127.0.0.1",0)); print(s.getsockname()[1])')
# WARIS_DAY_MS: the heirs' DAY made 2 s here so one check waits a real wait (tests only; never from a request).
env RK_RELAY_DATA="$D" WARIS_DAY_MS=2000 "$@" php -S 127.0.0.1:"$PORT" web/relay/index.php > "$S/php.log" 2>&1 &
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
}
serve "$S"
python3 scripts/test_relay.py "http://127.0.0.1:$PORT/r"
# One address's new books in a day (BC-1580), and that the address itself is nowhere in the store.
stop; mkdir -p "$S/addr"
serve "$S/addr" RK_RELAY_NEW_BOOKS_ADDR=3
python3 scripts/test_relay.py "http://127.0.0.1:$PORT/r" --addr
[ -s "$S/addr/addr.json" ] || { echo "the relay counted no address"; exit 1; }
if grep -rqaF 127.0.0.1 "$S/addr"; then echo "the relay kept an address"; exit 1; fi
echo "no address is kept"
