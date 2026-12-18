#!/usr/bin/env bash
# Boots a real Paper 1.21.11 server with the built plugin, joins with a real
# client (mineflayer bot, OP) and checks what the player actually sees in chat,
# not only what the server log says.
set -euo pipefail

PLUGIN_JAR="${1:-}"
PROBE_JAR="${2:-}"
if [[ -z "${PLUGIN_JAR}" || -z "${PROBE_JAR}" || ! -f "${PLUGIN_JAR}" || ! -f "${PROBE_JAR}" ]]; then
  echo "usage: $0 <Luna-Plugin jar> <LunaSmokeProbe jar>" >&2
  exit 2
fi
abspath() { echo "$(cd "$(dirname "$1")" && pwd)/$(basename "$1")"; }
PLUGIN_JAR="$(abspath "${PLUGIN_JAR}")"
PROBE_JAR="$(abspath "${PROBE_JAR}")"

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
BOT_SCRIPT="$(cd "${SCRIPT_DIR}/.." && pwd)/smoke/bot.js"

MC_VERSION="1.21.11"
BUILDS_URL="https://fill.papermc.io/v3/projects/paper/versions/${MC_VERSION}/builds"

WORK_DIR="$(mktemp -d)"
SERVER_DIR="${WORK_DIR}/server"
BOT_CHAT_LOG="${WORK_DIR}/bot-chat.log"
mkdir -p "${SERVER_DIR}/plugins"
cp "${PLUGIN_JAR}" "${PROBE_JAR}" "${SERVER_DIR}/plugins/"
: > "${BOT_CHAT_LOG}"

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
enforce-secure-profile=false
level-type=minecraft\:flat
generate-structures=false
spawn-protection=0
view-distance=2
simulation-distance=2
max-players=5
white-list=false
motd=Luna CI smoke test
enable-rcon=false
PROPS

# OP entry for the offline-mode bot so /luna is allowed for it.
python3 - "${SERVER_DIR}/ops.json" <<'PY'
import hashlib, json, sys, uuid

name = "SmokeBot"
raw = bytearray(hashlib.md5(("OfflinePlayer:" + name).encode("utf-8")).digest())
raw[6] = (raw[6] & 0x0F) | 0x30
raw[8] = (raw[8] & 0x3F) | 0x80
entry = [{"uuid": str(uuid.UUID(bytes=bytes(raw))), "name": name, "level": 4, "bypassesPlayerLimit": True}]
with open(sys.argv[1], "w", encoding="utf-8") as handle:
    json.dump(entry, handle, indent=2)
PY

cd "${SERVER_DIR}"
mkfifo console.in
java -Xms768M -Xmx1536M -jar paper.jar --nogui < console.in > server.log 2>&1 &
SERVER_PID=$!
exec 3> console.in

cleanup() {
  exec 3>&- 2>/dev/null || true
  exec 4>&- 2>/dev/null || true
  for pid in "${BOT_PID:-}" "${SERVER_PID:-}"; do
    if [[ -n "${pid}" ]] && kill -0 "${pid}" 2>/dev/null; then
      kill "${pid}" 2>/dev/null || true
    fi
  done
}
trap cleanup EXIT

echo "==> Waiting for the server to start"
for _ in $(seq 1 240); do
  if grep -q "Done (" server.log 2>/dev/null; then
    break
  fi
  if ! kill -0 "${SERVER_PID}" 2>/dev/null; then
    echo "Server exited during startup" >&2
    tail -n 150 server.log >&2
    exit 1
  fi
  sleep 1
done
if ! grep -q "Done (" server.log; then
  echo "Server did not start in time" >&2
  tail -n 150 server.log >&2
  exit 1
fi

echo "==> Joining with the bot"
mkfifo bot.in
node "${BOT_SCRIPT}" "${BOT_CHAT_LOG}" < bot.in > bot.log 2>&1 &
BOT_PID=$!
exec 4> bot.in

echo "==> Waiting for the bot to join"
for _ in $(seq 1 120); do
  if grep -q "| SPAWNED" "${BOT_CHAT_LOG}" 2>/dev/null; then
    break
  fi
  if grep -q "ECONNREFUSED" bot.log 2>/dev/null; then
    echo "Bot could not connect to the server" >&2
    cat bot.log >&2
    exit 1
  fi
  if ! kill -0 "${BOT_PID}" 2>/dev/null; then
    echo "Bot exited before spawning" >&2
    cat bot.log >&2
    exit 1
  fi
  sleep 1
done
if ! grep -q "| SPAWNED" "${BOT_CHAT_LOG}"; then
  echo "Bot did not spawn in time" >&2
  cat bot.log >&2
  tail -n 80 server.log >&2
  exit 1
fi
sleep 3

console() {
  echo "$1" >&3
  sleep 2
}

bot_say() {
  echo "$1" >&4
  sleep 2
}

echo "==> Running smoke scenario"
console "probe-broadcast"
console "say hidden-from-console"
console "say Петрович гандон"
console "pac pac-hidden-console"
console "luna minecraft:say visible-from-luna"
console "luna say hidden-from-luna"
console "luna pac pac-hidden-from-luna"
bot_say "/pac pac-hidden-player"
echo "/warn SmokeBot" >&4
sleep 0.7
echo "/pac pac-during-warn" >&4
sleep 2
sleep 3
console "say hidden-after-window"
console "mute SmokeBot"
sleep 3
bot_say "/ban Somebody"
sleep 3
bot_say "/probe-broadcast"
bot_say "player-chat-test"
bot_say "/luna version"
bot_say "/luna minecraft:say visible-from-player-luna"
bot_say "/luna luna version"
sleep 3
bot_say "/luna say hidden-from-player-luna"

console "stop"
wait "${SERVER_PID}" || true
sleep 2
kill "${BOT_PID}" 2>/dev/null || true
wait "${BOT_PID}" 2>/dev/null || true
exec 3>&- || true
exec 4>&- || true

echo "==> What the player (bot) received"
cat "${BOT_CHAT_LOG}"

fail=0
check_bot_present() {
  if grep -qF -- "$1" "${BOT_CHAT_LOG}"; then
    echo "  ok: player sees: $1"
  else
    echo "  FAIL: player should see: $1"
    fail=1
  fi
}
check_bot_absent() {
  if grep -qF -- "$1" "${BOT_CHAT_LOG}"; then
    echo "  FAIL: player should NOT see: $1"
    fail=1
  else
    echo "  ok: player does not see: $1"
  fi
}
check_server_present() {
  if grep -qF -- "$1" server.log; then
    echo "  ok: server log has: $1"
  else
    echo "  FAIL: server log is missing: $1"
    fail=1
  fi
}
check_server_absent() {
  if grep -qF -- "$1" server.log; then
    echo "  FAIL: server log should not have: $1"
    fail=1
  else
    echo "  ok: server log does not have: $1"
  fi
}

echo "==> Server and console messages are hidden"
check_bot_absent "[Server] hidden-from-console"
check_bot_absent "Петрович"
check_bot_absent "[Server] hidden-from-luna"
check_bot_absent "[Server] hidden-after-window"
check_bot_absent "[Server] hidden-from-player-luna"
check_bot_absent "[Server] pac-hidden-console"
check_bot_absent "[Server] pac-hidden-player"
check_bot_absent "[Server] pac-hidden-from-luna"
check_bot_absent "broadcast-should-be-hidden"

echo "==> /ban, /mute, /warn keep their output"
check_bot_present "warn-output-visible"
check_bot_present "mute-output-visible"
check_bot_present "ban-output-visible"
check_bot_present "[Server] pac-during-warn"

echo "==> Player chat and /luna"
check_bot_present "player-chat-test"
check_bot_present "executed as server: version"
check_bot_present "[Server] visible-from-luna"
check_bot_present "[Server] visible-from-player-luna"
check_bot_present "/luna cannot run /luna."
check_bot_absent "Unknown or incomplete command"

echo "==> What the server log shows"
check_server_present "[Server] visible-from-luna"
check_server_present "Luna enabled: server/console messages are hidden"
check_server_present "Paper version"
check_server_absent "is not filtered"

if [[ "${fail}" -ne 0 ]]; then
  echo "==> Smoke test failed; server log tail:"
  tail -n 150 server.log
  echo "==> bot log:"
  cat bot.log
  exit 1
fi
echo "==> Smoke test passed"
