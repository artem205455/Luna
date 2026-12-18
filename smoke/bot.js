// Real client for the Luna smoke test: joins the test server as an OP player,
// records every message it receives and sends the lines it is given on stdin.
const fs = require('fs')
const readline = require('readline')
const mineflayer = require('mineflayer')

const host = process.env.MC_HOST || '127.0.0.1'
const port = Number(process.env.MC_PORT || '25565')
const username = process.env.MC_BOT_NAME || 'SmokeBot'
const chatLog = process.argv[2] || 'bot-chat.log'

function record (kind, text) {
  fs.appendFileSync(chatLog, kind + ' | ' + String(text).replace(/\r?\n/g, ' ') + '\n')
}

const bot = mineflayer.createBot({
  host,
  port,
  username,
  version: '1.21.11',
  hideErrors: false
})

bot.on('message', (jsonMsg, position) => {
  record('message[' + (position || 'unknown') + ']', jsonMsg.toString())
})

bot.on('chat', (from, message) => {
  record('chat', from + ': ' + message)
})

bot.once('spawn', () => {
  record('event', 'SPAWNED')
  console.log('BOT SPAWNED')
})

bot.on('kicked', (reason) => record('event', 'KICKED ' + JSON.stringify(reason)))
bot.on('error', (err) => record('event', 'ERROR ' + err.message))
bot.on('end', (reason) => record('event', 'END ' + reason))

const rl = readline.createInterface({ input: process.stdin })
rl.on('line', (line) => {
  const text = line.trim()
  if (!text) return
  if (text === 'quit') {
    bot.quit()
    rl.close()
    return
  }
  console.log('SEND ' + text)
  bot.chat(text)
})
