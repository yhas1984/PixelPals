// Ejecutar con node tools/patito_marinero/fase1/revisar.mjs
// Pruebas estáticas. Solo escribe en docs, nunca en los recursos de Android.
import { execFileSync } from 'node:child_process'
import { readFileSync, writeFileSync } from 'node:fs'
import { fileURLToPath } from 'node:url'
import assert from 'node:assert/strict'
process.chdir(fileURLToPath(new URL('../../../', import.meta.url)))
const dir = 'docs/companion/patito-marinero/fase1'
const output = name => dir + '/' + name
const run = (bin, args, input) => execFileSync(bin, args, { input, maxBuffer: 16e6 })
const magick = (...args) => run('magick', args)
const poses = ['M8', 'M14', 'M4', 'M1', 'M7', 'C18']
const labels = ['De pie', 'Paso', 'Despegue', 'Nado', 'Aterrizaje', 'Sueño']
const ages = ['bebe', 'adulto']
const stages = ['Bebé', 'Adulto']
const banks = ['main/assets/pets/patito/baby', 'carePreview/assets/pets/patito']
const read = f => JSON.parse(readFileSync(f))
const data = []

function bounds(pixels, s, index, alpha) {
  let left = s, top = s, right = 0, bottom = 0
  for (let y = 0; y < s; y++) for (let x = 0; x < s; x++) {
    const pos = (Math.floor(index / 3) * s + y) * 3 * s + (index % 3) * s + x
    if (pixels[pos] <= alpha) continue
    left = Math.min(left, x)
    top = Math.min(top, y)
    right = Math.max(right, x + 1)
    bottom = Math.max(bottom, y + 1)
  }
  assert.ok(right > left && bottom > top, 'Celda vacía')
  return { left, top, width: right - left, height: bottom - top, bottom,
    gap: Math.min(left, top, s - right, s - bottom) }
}

for (const [j, age] of ages.entries()) {
  const root = 'app/src/' + banks[j] + '/'
  const atlas = { M: root + 'patito_motion_v2', C: root + 'care_v1' }
  const sources = poses.map(key => {
    const name = atlas[key[0]], n = Number(key.slice(1)), spec = read(name + '.json')
    assert.ok(spec.frameWidth === 256 && spec.frameHeight === 256 && spec.frameCount > n)
    return name + '.png[256x256+' + n % spec.columns * 256 + '+' + Math.floor(n / spec.columns) * 256 + ']'
  })
  const base = output('base-' + age + '.png'), art = output('marinero-' + age + '.png')
  magick('montage', ...sources, '-background', 'none', '-tile', '3x2', '-geometry', '256x256+0+0', base)
  const mask = f => magick(f, '-alpha', 'extract', '-depth', '8', 'gray:-')
  const a = mask(base), b = mask(art)
  assert.equal(magick(art, '-format', '%wx%h', 'info:').toString(), '1536x1024')
  assert.equal(b.length, 6 * 512 * 512)
  for (const [i, pose] of poses.entries()) {
    const original = bounds(a, 256, i, 12), dressed = bounds(b, 512, i, 12)
    data.push({ age, pose, original, dressed })
  }
}

// Exportación de muestras de revisión. Misma calibración en pie y en marcha.
// Las poses no forman un ciclo. El lienzo de prueba añade 16 unidades por lado.
const factors = [[.506, .506, .519, .49, .515, .465], [.45, .45, .486, .49, .497, .459]]
const sprite = (id, png, w, h) => '<image id="'+id+'" width="'+w+'" height="'+h+
  '" xlink:href="data:image/png;base64,'+png.toString('base64')+'"/>'
const draw = (id, i, s, x, y, scale) =>
  '<svg x="'+x+'" y="'+y+'" width="'+s*scale+'" height="'+s*scale+
  '" viewBox="'+i%3*s+' '+Math.floor(i/3)*s+' '+s+' '+s+
  '" overflow="hidden"><use xlink:href="#'+id+'"/></svg>'
function render(name, w, h, defs, body) {
  const svg = '<svg xmlns="http://www.w3.org/2000/svg" xmlns:xlink="http://www.w3.org/1999/xlink" width="'+w+
    '" height="'+h+'"><defs>'+defs+'</defs>'+body+'</svg>'
  run('rsvg-convert', ['-o', output(name+'.png')], svg)
}
const cell = 288, pad = (cell - 256) / 2
const board = []
for (const [j, age] of ages.entries()) {
  const src = output('marinero-'+age+'.png')
  // El exportador descarta únicamente alfa residual de la fuente (1–12 de 255).
  const png = magick(src, '-channel', 'A', '-fx', 'u.a<=12/255?0:u.a', '+channel', 'png:-')
  let body = ''
  for (const [i, pose] of poses.entries()) {
    const row = data[j*6+i], {original:a, dressed:b} = row
    const scale = factors[j][i]
    const x = pad + a.left + a.width / 2 - (b.left + b.width / 2) * scale
    const y = pad + a.bottom - b.bottom * scale
    assert.ok(b.gap >= 12, 'La fuente invade el borde de la celda')
    row.scale = scale
    row.translation = [x, y].map(v => +v.toFixed(3))
    body += draw('src', i, 512, i%3*cell+x, Math.floor(i/3)*cell+y, scale)
  }
  const id = 'prueba-'+age
  render(id, cell*3, cell*2, sprite('src', png, 1536, 1024), body)
  const pixels = magick(output(id+'.png'), '-alpha', 'extract', '-depth', '8', 'gray:-')
  board.push(sprite('base'+j, readFileSync(output('base-'+age+'.png')), 768, 512))
  board.push(sprite('look'+j, readFileSync(output(id+'.png')), cell*3, cell*2))
  for (const [i, pose] of poses.entries()) {
    const row = data[j*6+i], a = row.original
    const all = bounds(pixels, cell, i, 0), b = bounds(pixels, cell, i, 12)
    const delta = b.bottom - pad - a.bottom
    assert.ok(all.gap >= 6, age+' '+pose+' margen '+all.gap)
    assert.ok(Math.abs(delta) <= 1, age+' '+pose+' apoyo '+delta)
    row.proof = { ...b, fullGap: all.gap, delta }
  }
}

// Cálculo de referencia con el tamaño de actor de Inicio y un sprite de escritorio de 240 px.
const stageScale = [.78*.822, 1]
const home = 290/256 * .94 * .72
const desktop = 240/256 * 1.317 * .72
const ink = '#152c45', cream = '#fff8ec', blue = '#a4dadd'
const rect = (x,y,w,h,color,r=0) =>
  `<rect x="${x}" y="${y}" width="${w}" height="${h}" rx="${r}" fill="${color}"/>`
const text = (x,y,value,size,color,weight=700,anchor='middle') =>
  `<text x="${x}" y="${y}" font-family="Lato, sans-serif" font-weight="${weight}" font-size="${size}" fill="${color}" text-anchor="${anchor}">${value}</text>`
function pet(j,i,x,ground,scale,base=false) {
  const size = base ? 256 : cell
  const bottom = data[j*6+i].original.bottom + (base ? 0 : pad)
  return draw((base?'base':'look')+j, i, size, x - size/2*scale, ground - bottom*scale, scale)
}
let proof = rect(0,0,1380,980,ink)
proof += text(40,58,'Patito Marinero',38,cream,900,'start')
proof += text(1338,55,'PIXELPALS     /     ESTUDIO DE VESTUARIO     01',16,blue,700,'end')
for (const [i,label] of labels.entries()) {
  const x = 186+i*212
  proof += text(x,112,label,21,cream)
  for(const [j,stage] of stages.entries()) {
    const row = data[j*6+i], scale = stageScale[j] * desktop
    const ratio = data[i].proof.height*stageScale[0]/data[i+6].proof.height
    assert.ok(ratio < .82 && ratio > .62, 'Revisar el crecimiento de '+poses[i])
    row.homePx = Math.round(row.proof.height*stageScale[j]*home)
    row.desktopPx = Math.round(row.proof.height*scale)
    for (const [k,color] of [ink,cream].entries()) {
      const y = 302+j*211+k*424
      if (i===0) {
        if (k===1 && j===0) proof += rect(20,y-182,1340,415,color,16)
        proof += text(57,y-69,stage,16,k ? ink : blue)
      }
      proof += pet(j,i,x,y,scale)
    }
  }
}
render('escritorio',1380,980,board.join(''),proof)

for (const [j,stage] of stages.entries()) {
  let page = rect(0,0,1440,768,'#f8f2e7')
  page += text(34,55,'Patito Marinero   /   '+stage,34,ink,900,'start')
  page += text(1406,54,'ORIGINAL    →    MARINERO',17,ink,700,'end')
  for (const [i,label] of labels.entries()) {
    const x = 24+i%3*468, y = 88+Math.floor(i/3)*334
    page += rect(x,y,456,320,'#fffdf9',18)
    page += text(x+20,y+33,poses[i]+'    '+label,19,ink,700,'start')
    page += rect(x+18,y+286,420,1,'#acd1c9')
    page += pet(j,i,x+116,y+286,.92,true) + pet(j,i,x+339,y+286,.92)
  }
  render('comparativa-'+ages[j],1440,768,board.join(''),page)
}

const room = magick('app/src/main/assets/home3d/backdrops/patito_cozy.webp','png:-')
const backdrop = sprite('room',room,1000,760)
let sample = '<use xlink:href="#room"/>'
for (const j of [0,1]) {
  const x = 413 + j*172
  sample += `<ellipse cx="${x}" cy="612" rx="${j ? 59 : 38}" ry="7" fill="#6d3819" opacity=".19"/>`
  sample += pet(j,0,x,612,stageScale[j]*home)
}
render('inicio',1000,760,board.join('')+backdrop,sample)
let scene = ''
for (let i=0; i<6; i++) {
  const x=i%3*380, y=Math.floor(i/3)*312
  scene += `<svg x="${x}" y="${y}" width="380" height="312" viewBox="310 420 380 312" overflow="hidden"><use xlink:href="#room"/>`
  scene += rect(333,437,137,32,ink,16) + text(401,459,labels[i],17,cream)
  for (const j of [0,1]) scene += pet(j,i,401+j*186,679-(i===2?31:0),stageScale[j]*home)
  scene += '</svg>'
}
render('hogar',1140,624,board.join('')+backdrop,scene)
const rows = data.map(r => [r.age,r.pose,r.original.height,r.proof.height,r.dressed.gap,
  r.proof.fullGap,r.proof.delta,r.scale,...r.translation,r.homePx,r.desktopPx])
const header = 'etapa,pose,alto_base,alto_prueba,margen_fuente_a13,margen_prueba_a1,delta_base_y,escala,dx,dy,inicio_px,escritorio_px'
writeFileSync(output('medidas.csv'), [header,...rows.map(v=>v.join(','))].join('\n')+'\n')
console.log('12 poses verificadas. Margen mínimo en muestras:',Math.min(...data.map(r=>r.proof.fullGap)))
