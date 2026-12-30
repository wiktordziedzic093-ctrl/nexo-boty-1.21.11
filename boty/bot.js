const fs = require('fs'), http = require('http'), mineflayer = require('mineflayer')
const { pathfinder, Movements, goals } = require('mineflayer-pathfinder')
const { Vec3 } = require('vec3')
const cfg = JSON.parse(fs.readFileSync(__dirname + '/config.json', 'utf8'))
const sleep = ms => new Promise(r => setTimeout(r, ms))
let gens = [], blok = '', pay = { nick: 'nexo_341', kwota: '1m' }
const boty = new Map() // nick -> stan

function start (def, idx) {
  if (boty.has(def.nick)) return
  const bot = mineflayer.createBot({ host: cfg.host, port: cfg.port, username: def.nick, auth: cfg.auth, version: cfg.version })
  const s = { bot, idx, status: 'laczy', wykopane: 0, gotowy: false, ucieka: false, timery: [] }
  boty.set(def.nick, s)
  bot.loadPlugin(pathfinder)
  bot.once('spawn', async () => {
    await sleep(3000); bot.chat('/login ' + def.haslo)
    for (const k of cfg.komendyWejscia) { await sleep(5000); bot.chat(k) }
    await sleep(5000)
    const m = new Movements(bot); m.canDig = false; m.allow1by1towers = false; m.scafoldingBlocks = []
    bot.pathfinder.setMovements(m)
    s.gotowy = true; s.status = 'gotowy'
    s.timery.push(setInterval(() => bot.chat(`/pay ${pay.nick} ${pay.kwota}`), 5 * 60 * 1000))
    s.timery.push(setInterval(() => pilnuj(s), 200))
    kop(s)
  })
  bot.on('error', e => { s.status = 'blad: ' + e.message; console.log(def.nick, e.message) })
  bot.on('kicked', r => console.log(def.nick, 'wyrzucony', JSON.stringify(r)))
  bot.on('end', () => { s.timery.forEach(clearInterval); s.gotowy = false; if (boty.get(def.nick) === s) boty.delete(def.nick) })
}

const wrog = s => Object.values(s.bot.players).find(p => p.entity && p.username !== s.bot.username &&
  !boty.has(p.username) && !cfg.sojusznicy.includes(p.username) &&
  p.entity.position.distanceTo(s.bot.entity.position) <= cfg.dystansUcieczki)

async function pilnuj (s) {
  const bot = s.bot, w = !s.ucieka && bot.entity && wrog(s)
  if (!w) return
  s.ucieka = true; s.status = 'ucieka przed ' + w.username
  try {
    bot.pathfinder.setGoal(null); bot.stopDigging()
    const d = bot.entity.position.minus(w.entity.position)
    const yaw = Math.atan2(-d.x, -d.z)
    const el = bot.inventory.items().find(i => i.name === 'elytra')
    if (el) await bot.equip(el, 'torso')
    const fw = bot.inventory.items().find(i => i.name === 'firework_rocket')
    if (fw) await bot.equip(fw, 'hand')
    await bot.look(yaw, 0.6, true)
    bot.setControlState('jump', true); await sleep(150); bot.setControlState('jump', false); await sleep(300)
    await bot.elytraFly()
    if (fw) bot.activateItem()
    await sleep(3000)
  } catch (e) {
    console.log(bot.username, 'ucieczka:', e.message)
    bot.setControlState('forward', true); bot.setControlState('sprint', true); await sleep(3000)
  }
  bot.clearControlStates()
  await sleep(30000)
  s.ucieka = false
}

async function kop (s) {
  const bot = s.bot
  while (s.gotowy) {
    await sleep(250)
    if (s.ucieka || !gens.length) continue
    const moje = gens.filter((_, i) => i % cfg.boty.length === s.idx)
    const cel = (moje.length ? moje : gens).map(g => new Vec3(g[0], g[1], g[2]))
      .find(p => bot.blockAt(p)?.name === blok)
    const daleko = gens[0] && bot.entity.position.distanceTo(new Vec3(...gens[0])) > 4
    try {
      if (!cel && !daleko) { s.status = 'czeka na generator'; continue }
      const p = cel || new Vec3(...gens[0])
      if (bot.entity.position.distanceTo(p) > 4) {
        s.status = 'idzie'; await bot.pathfinder.goto(new goals.GoalNear(p.x, p.y, p.z, 3))
      }
      if (!cel || s.ucieka) continue
      const kilof = bot.inventory.items().find(i => i.name.endsWith('_pickaxe'))
      if (kilof) await bot.equip(kilof, 'hand')
      s.status = 'kopie'; await bot.dig(bot.blockAt(p), true); s.wykopane++
    } catch (e) { if (!s.ucieka) s.status = 'problem: ' + e.message; await sleep(1000) }
  }
}

http.createServer((req, res) => {
  // naglowek x-nexo blokuje zapytania ze stron w przegladarce
  if (req.headers['x-nexo'] !== '1') { res.writeHead(403); return res.end() }
  let body = ''
  req.on('data', c => { body += c })
  req.on('end', () => {
    try {
      const c = body ? JSON.parse(body) : {}
      if (c.akcja === 'start') cfg.boty.forEach((d, i) => setTimeout(() => start(d, i), i * 8000))
      if (c.akcja === 'stop') for (const s of boty.values()) s.bot.quit()
      if (c.gens) { gens = c.gens; blok = c.blok.replace('minecraft:', '') }
      if (c.payNick) pay = { nick: c.payNick, kwota: c.payKwota }
      res.end([`generatory: ${gens.length}, /pay ${pay.nick} ${pay.kwota} co 5 min`,
        ...[...boty].map(([n, s]) => `${n}: ${s.status}, wykopane ${s.wykopane}`)].join('\n'))
    } catch (e) { res.writeHead(400); res.end(e.message) }
  })
}).listen(8765, '127.0.0.1', () => console.log('Boty czekaja na GUI (port 8765)'))
