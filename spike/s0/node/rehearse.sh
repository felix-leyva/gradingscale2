#!/usr/bin/env bash
# The rehearsal of real-check.mjs: the same script against the database emulator and a local stand-in
# for Auth and the management API.
#
#   rehearse.sh <state-dir> [real-check options...]
#
# Without the Android agent, run it under `unshare -rn` (after `ip link set lo up`): nothing can then
# reach a real server. With it, the Android emulator and adb are outside such a namespace; the CLI is
# pointed at a dead proxy and local endpoints instead.
set -euo pipefail

here=$(cd "$(dirname "$0")" && pwd)
state=$(realpath "$1")
shift
mkdir -p "$state/xdg" "$state/emulator"

export XDG_CONFIG_HOME="$state/xdg" NO_UPDATE_NOTIFIER=1
# The CLI takes the stand-in for a real server; it hands data and rules on to the emulator.
for name in REALTIME RTDB_MANAGEMENT TOKEN RESOURCEMANAGER SERVICE_USAGE API IAM; do
  export "FIREBASE_${name}_URL=http://127.0.0.1:9199"
done
export HTTPS_PROXY=http://127.0.0.1:9 HTTP_PROXY=http://127.0.0.1:9 NO_PROXY=127.0.0.1,localhost
export FIREBASE_TOKEN=rehearsal
export S0_STATE_DIR="$state" S0_FAKE_AUTH=http://127.0.0.1:9199
export RTDB_S0_TEST_URL="${RTDB_S0_TEST_URL:-http://127.0.0.1:9000/?ns=demo-gradingscale-s0-test}"

started=()
trap 'for pid in "${started[@]}"; do kill "$pid" 2>/dev/null || true; done' EXIT

listening() { (exec 3<>"/dev/tcp/127.0.0.1/$1") 2>/dev/null; }
await() { for _ in $(seq 300); do listening "$1" && return 0; sleep 0.2; done; echo "port $1 never opened" >&2; return 1; }

if ! listening 9000; then
  cp "$here/../../../firebase/firebase.json" "$state/emulator/"
  (cd "$state/emulator" && exec firebase emulators:start --only database --project demo-gradingscale >emulator.log 2>&1) &
  started+=($!)
  await 9000
fi
if ! listening 9199; then
  node "$here/fake-google.mjs" >"$state/fake-google.log" 2>&1 &
  started+=($!)
  await 9199
fi

node "$here/real-check.mjs" --rehearse --out "$state/run.log" "$@"
