#!/usr/bin/env bash
# Boots a real Paper 1.21.11 server with the built plugin and checks the behaviour
# from the server console. Run locally or by .github/workflows/ci.yml.
set -euo pipefail

PLUGIN_JAR="${1:-}"
if [[ -z "${PLUGIN_JAR}" || ! -f "${PLUGIN_JAR}" ]]; then
  echo "usage: $0 <path to Luna plugin jar>" >&2
  exit 2
fi
PLUGIN_JAR="$(cd "$(dirname "${PLUGIN_JAR}")" && pwd)/$(basename "${PLUGIN_JAR}")"

MC_VERSION="1.21.11"
BUILDS_URL="https://fill.papermc.io/v3/projects/paper/versions/${MC_VERSION}/builds"

WORK_DIR="$(mktemp -d)"
SERVER_DIR="${WORK_DIR}/server"
mkdir -p "${SERVER_DIR}/plugins"
cp "${PLUGIN_JAR}" "${SERVER_DIR}/plugins/"

echo "==> Resolving Paper ${MC_VERSION} download"
PAPER_URL="$(curl -fsSL "${BUILDS_URL}" | python3 -c '
import json, sys
builds = json.load(sys.stdin)
stable = [b for b in builds if b.get("channel") == "STABLE"] or builds
print(next(iter(stable[0]["downloads"].values()))["url"])
')"
echo "==> Downloading ${PAPER_URL}"
curl -fsSL -o "${SERVER_DIR}/paper.jar" "${PAPER_URL}"

echo "eula=true" > "${SERVER_DIR}/eula.txt"
cat > "${SERVER_DIR}/server.properties" <<'PROPS'
online-mode=false
level-type=minecraft\:flat
generate-structures=false
spawn-protection=0
view-distance=2
simulation-distance=2
max-players=5
motd=Luna CI smoke test
enable-rcon=false
PROPS

cd "${SERVER_DIR}"
mkfifo console.in
java -Xms768M -Xmx1536M -jar paper.jar --nogui < console.in > server.log 2>&1 &
SERVER_PID=$!
exec 3> console.in

cleanup() {
  exec 3>&- 2>/dev/null || true
  if kill -0 "${SERVER_PID}" 2>/dev/null; then
    kill "${SERVER_PID}" 2>/dev/null || true
  fi
}
trap cleanup EXIT

echo "==> Waiting for the server to start"
for _ in $(seq 1 240); do
  if grep -q "Done (" server.log 2>/dev/null; then
    break
  fi
  if ! kill -0 "${SERVER_PID}" 2>/dev/null; then
    echo "Server exited during startup" >&2
    tail -n 120 server.log >&2
    exit 1
  fi
  sleep 1
done

if ! grep -q "Done (" server.log; then
  echo "Server did not start in time" >&2
  tail -n 120 server.log >&2
  exit 1
fi

send() {
  echo "$1" >&3
  sleep 2
}

echo "==> Running smoke commands"
send "luna version"
send "luna minecraft:say visible-from-luna"
send "say hidden-from-console"
send "luna luna version"
send "luna say hidden-from-luna"
send "stop"

wait "${SERVER_PID}" || true
exec 3>&- || true

fail=0
check_present() {
  if grep -qF -- "$1" server.log; then
    echo "  ok: present: $1"
  else
    echo "  FAIL: missing from server.log: $1"
    fail=1
  fi
}
check_absent() {
  if grep -qF -- "$1" server.log; then
    echo "  FAIL: should be hidden: $1"
    fail=1
  else
    echo "  ok: hidden: $1"
  fi
}

check_present "Luna enabled: server/console messages are hidden"
check_present "Paper version"
check_present "[Server] visible-from-luna"
check_present "Luna: /luna cannot run /luna."
check_absent  "Vanilla /say not found"
check_absent  "[Server] hidden-from-console"
check_absent  "[Server] hidden-from-luna"

if [[ "${fail}" -ne 0 ]]; then
  echo "==> Smoke test failed; last 200 log lines:"
  tail -n 200 server.log
  exit 1
fi
echo "==> Smoke test passed"
