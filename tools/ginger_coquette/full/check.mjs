import fs from 'node:fs'
import assert from 'node:assert/strict'

const dir = process.argv[2] || 'docs/companion/ginger-coquette/fase3'
function read(name) {
  const [head,...lines] = fs.readFileSync(dir+'/'+name+'.csv','utf8').trim().split(/\r?\n/)
  const fields = head.split(',')
  return lines.map(line => {
    const row = line.split(',')
    assert.equal(row.length, fields.length)
    return Object.fromEntries(fields.map((f,i) => [f,row[i]]))
  })
}
const cells = read('cells'), timeline = read('timeline'), clips = read('clips')
const tree = 'APPROACH COIL ASCEND_LOW LAND_LOW COIL_LOW ASCEND_MID LAND_MID COIL_MID ASCEND_TOP LAND_TOP PERCH COIL_TOP DESCEND LAND_FLOOR RETURN DONE'
const hit = 'CROUCH POUNCE LAND_HIT CHASE HOP HOP_LAND'
const range = (prefix,n) => Array.from({length:n}, (_,i) => prefix+i)
assert.equal(cells.length,93)
assert.equal(clips.filter(c => c.key.startsWith('C')).reduce((n,c)=>n + +c.ms,0),24000)
assert.deepEqual(new Set(clips.map(c=>c.key)),new Set([...range('C',24),'M0','M1',...range('M',16).slice(8)]))
for (const stage of ['bebe','adulta']) {
  const baby = stage === 'bebe'
  const atlas = cells.filter(c=>c.stage===stage)
  const expected = [...range('C',24),...range('M',baby?19:24),...(baby ? ['T22','T23'] : [])]
  assert.deepEqual(atlas.map(c=>c.key).sort(),expected.sort())
  for(const c of atlas) {
    const bottom = c.key.startsWith('C') ? 238 : c.key === 'M12' ? (baby?323:301) : 368
    assert.equal(+c.bottom,bottom)
    assert.equal(c.bottom,c.target)
    assert(+c.margin>=4 && +c.right>+c.left && +c.bottom>+c.top)
  }
  assert.equal(atlas.find(c=>c.key==='M0').top,atlas.find(c=>c.key==='M1').top)
  const frames = timeline.filter(t=>t.stage===stage)
  assert.equal(frames.length*2,timeline.length)
  frames.forEach((f,i)=>{
    assert.equal(+f.frame,i)
    assert(expected.includes(f.key))
    assert([f.x,f.y,f.ballX,f.ballY,f.swing].every(v=>Number.isFinite(+v)))
  })
  const visit = frames.filter(t=>t.scene==='tree')
  const ball = frames.filter(t=>t.scene==='yarn')
  const phases = rows => rows.map(t=>t.phase).filter((p,i,a)=>p!==a[i-1]).join(' ')
  assert.equal(phases(visit),tree)
  for(const [phase,x,y] of [['LAND_LOW',189,525],['LAND_MID',222,430],['LAND_TOP',132,298],['LAND_FLOOR',380,650],['DONE',435,650]]) {
    assert(visit.filter(t=>t.phase===phase).every(t=>+t.x===x && +t.y===y))
  }
  assert(visit.some(t=>t.phase==='LAND_MID' && t.key==='M1' && Math.abs(+t.swing)>1))
  assert(visit.some(t=>t.phase==='PERCH' && t.key==='M1'))
  const end = ball.at(-1)
  assert([2,3].includes(+end.hits))
  assert.equal(phases(ball),[...Array(+end.hits).fill(hit),'DONE'].join(' '))
  assert.equal(+end.ballX,525)
  assert.equal(+end.ballY,550)
  const gaps = ball.filter(t=>t.phase==='HOP_LAND').map(t=>Math.abs(t.x-t.ballX))
  assert(Math.min(...gaps)>=169.99)
  console.log(stage,atlas.length,'poses,',visit.length,'tree frames,',ball.length,'yarn frames, min hop gap',Math.min(...gaps))
}
