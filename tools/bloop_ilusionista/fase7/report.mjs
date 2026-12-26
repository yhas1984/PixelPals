import { readFileSync, writeFileSync, existsSync } from 'node:fs'
import assert from 'node:assert/strict'
const rows = file => readFileSync(file, 'utf8').trim().split('\n').slice(1).map(line => line.split(','))
const summary = ['host,age,mode,n,median_bitmap_mib,median_pss_mib,median_native_mib,median_graphics_mib']
for (const host of ['shop', 'desktop']) {
  const values = rows(host + '.csv')
  const shop = host === 'shop'
  const modes = shop ? ['illusionist','comparison','catalog'] : ['illusionist','original']
  const passes = shop ? 12 : 6
  assert.equal(values.length, modes.length * passes * 2)
  for (const stage of ['baby', 'adult']) for (const mode of modes) {
    const data = values.filter(row => row[0] === stage && row[2] === mode)
    assert.deepEqual(data.map(row => +row[1]), Array.from({length:passes},(_,i) => i+1))
    for (const row of data) {
      assert.ok(row.length === 7 && row.slice(3).every(n => n !== '' && Number.isFinite(+n)))
      if (mode === 'catalog') assert.equal(+row[3], 0)
      else assert.ok(+row[3] > 0)
    }
    const median = index => {
      const samples = data.map(row => Number(row[index])).sort((a,b) => a-b)
      return ((samples[passes / 2 - 1] + samples[passes / 2]) / 2048).toFixed(2)
    }
    summary.push([host,stage,mode,passes,...[3,4,5,6].map(median)].join(','))
  }
}
const frames = rows('frames.csv')
for (const row of frames) {
  assert.equal(row[13], 'true')
  assert.ok(row.slice(8,12).every(n => Number(n) > 0))
  assert.ok(existsSync('desktop-' + row.slice(0,4).join('-') + '.png'))
}
const handoff = rows('handoff.csv')
assert.equal(handoff.length,4)
for (const age of ['baby','adult']) for (const outfit of ['original','illusionist']) {
  const set = frames.filter(r => r[0] === age && r[2] === outfit)
  assert.equal(new Set(set.map(r => +r[1])).size,6)
  const ids = set.filter(r => r[1] === '1').map(r => +r[3])
  for (const id of [0,1,6,2,3,5,7]) assert.ok(ids.includes(id))
  const path = outfit === 'original' ? 'loose' : 'looks/bloop_ilusionista/' + age + '/ilusionista_motion_v2.webp'
  assert.ok(handoff.some(r => r[0] === age && r[2] === path && r[3] === '37'))
}
console.log(summary.join('\n'))
writeFileSync('../memory.csv',summary.join('\n') + '\n')
