import { readFileSync, writeFileSync, existsSync } from 'node:fs'
import assert from 'node:assert/strict'
const rows = file => readFileSync(file, 'utf8').trim().split('\n').slice(1).map(line => line.split(','))
const summary = ['host,age,mode,n,bitmap_mib,median_pss_mib,median_native_mib,median_graphics_mib']
for (const host of ['shop', 'desktop']) {
  const values = rows(host + '.csv')
  const modes = host === 'shop' ? ['sailor','comparison','catalog'] : ['sailor','original']
  assert.equal(values.length, modes.length * 6)
  for (const stage of ['baby', 'adult']) for (const mode of modes) {
    const data = values.filter(row => row[0] === stage && row[2] === mode)
    assert.deepEqual(data.map(row => row[1]).sort(), ['1','2','3'])
    const median = index => (data.map(row => Number(row[index])).sort((a,b) => a-b)[1] / 1024).toFixed(2)
    summary.push([host,stage,mode,3,...[3,4,5,6].map(median)].join(','))
  }
}
const frames = rows('frames.csv')
for (const row of frames) {
  assert.equal(row[13], 'true')
  assert.ok(row.slice(8,12).every(n => Number(n) > 0))
  assert.ok(existsSync('desktop-' + row.slice(0,4).join('-') + '.png'))
}
for (const age of ['baby', 'adult']) for (const outfit of ['original','sailor']) {
  const flight = frames.filter(r => r[0] === age && r[1] === '1' && r[2] === outfit)
  assert.ok(flight.some(r => Number(r[12]) > 0))
  assert.ok(flight.some(r => r[3] === '7' && Number(r[12]) === 0))
}
console.log(summary.join('\n'))
writeFileSync('../memory.csv',summary.join('\n') + '\n')
