import { readFileSync } from 'node:fs'
import { join } from 'node:path'
import assert from 'node:assert/strict'

// Input is deliberately limited to the numeric, comma-free CSV fields from the two device tests.
const [, , shop, soak] = process.argv
const read = path => readFileSync(path, 'utf8').trim()
function rows(path) {
  const [header, ...lines] = read(path).split(/\r?\n/)
  const names = header.split(',')
  return lines.map(line => {
    const cells = line.split(',')
    assert.equal(cells.length, names.length)
    return Object.fromEntries(names.map((key, index) => [key, /^\d+$/.test(cells[index]) ? Number(cells[index]) : cells[index]]))
  })
}
for (const dir of [shop, soak]) assert.match(read(join(dir, 'results.log')), /OK \(1 test\)/)
const fitting = rows(join(shop, 'CORGI/memory.csv')).filter(r => r.host === 'shop')
const depth = rows(join(shop, 'CORGI/depth.csv'))
const care = rows(join(shop, 'CORGI/care.csv'))
const actions = ['FEED', 'PLAY', 'PET', 'CLEAN', 'REST', 'MEDICINE']
assert.equal(fitting.length, 10)
assert.equal(depth.length, 2)
assert.equal(care.length, 2 * actions.length)
for (const stage of ['BABY', 'ADULT']) {
  const crossing = depth.find(r => r.stage === stage)
  assert(crossing && crossing.overlap_pixels > 1000)
  assert(crossing.unchanged_dog_pixels > crossing.overlap_pixels * 0.90)
  for (const [index, action] of actions.entries()) {
    const row = care.find(r => r.stage === stage && r.action === action)
    assert(row && row.first_row === index && row.max_color_error <= 2)
  }
}
const series = rows(join(soak, 'looks-soak.csv'))
const visits = rows(join(soak, 'looks-timing.csv'))
const ends = series.filter(r => r.host === 'released')
assert.equal(new Set(series.map(r => r.pid)).size, 1)
assert.equal(ends.length, 5)
assert.equal(series.length, 85)
assert.equal(visits.length, 20)
for (const end of ends) {
  assert.equal(end.old_desktop + end.old_home + end.previous_motion_kib, 0)
}
const mib = v => (v / 1024).toFixed(2)
console.log('host,stage,samples,bitmap_MiB,pss_min_MiB,pss_max_MiB,native_peak_MiB,graphics_peak_MiB')
for (const host of ['shop', 'home', 'desktop', 'released']) {
  for (const stage of host === 'released' ? ['BOTH'] : ['BABY', 'ADULT']) {
    const group = (host === 'shop' ? fitting : series).filter(r => r.host === host && r.stage === stage)
    const perPass = host === 'home' || host === 'desktop' ? 4 : 1
    for (let pass = 1; pass <= 5; pass++) {
      const current = group.filter(r => (r.round ?? r.pass) === pass)
      assert.equal(current.length, perPass)
      if (perPass === 4) {
        assert.deepEqual(current.map(r => r.sample), [1, 2, 3, 4])
        assert(current.every(r => r.look === "FIREFIGHTER" && r.pid === series[0].pid))
        const visit = visits.filter(r => r.round === pass && r.host === host && r.stage === stage)
        assert.equal(visit.length, 1)
        const [record] = visit
        assert(record.look === 'FIREFIGHTER' && record.pid === series[0].pid)
        // The UI can redraw while LooksSoakTest writes the timing row on the IO dispatcher.
        assert.equal(record.wall_ms, current[3].wall_ms)
        assert(record.draws > 1 && record.draws >= current[2].draws && record.draws <= current[3].draws)
        assert.equal(record.gaps_us.split('|').length, record.draws - 1)
      }
    }
    const values = key => group.map(r => r[key])
    const peak = key => mib(Math.max(...values(key)))
    assert.equal(new Set(values('bitmap_kib')).size, 1)
    console.log([host, stage, group.length, peak('bitmap_kib'), mib(Math.min(...values('pss_kib'))),
      peak('pss_kib'), peak('native_kib'), peak('graphics_kib')].join(','))
  }
}
