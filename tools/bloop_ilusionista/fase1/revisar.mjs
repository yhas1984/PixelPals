import { execFileSync } from 'node:child_process'
import { readFileSync, writeFileSync } from 'node:fs'
import { fileURLToPath } from 'node:url'
import assert from 'node:assert/strict'
process.chdir(fileURLToPath(new URL('../../../', import.meta.url)))
const dir = 'docs/companion/bloop-ilusionista/fase1'
const output = name => dir + '/' + name
const run = (bin, args, input) => execFileSync(bin, args, { input, maxBuffer: 16e6 })
const magick = (...args) => run('magick', args)
const sprite = (id, png, w, h) => '<image id="'+id+'" width="'+w+'" height="'+h+
  '" xlink:href="data:image/png;base64,'+png.toString('base64')+'"/>'
const draw = (id, i, s, x, y, scale) =>
  '<svg x="'+x+'" y="'+y+'" width="'+s*scale+'" height="'+s*scale+
  '" viewBox="'+i%4*s+' '+Math.floor(i/4)*s+' '+s+' '+s+
  '" overflow="hidden"><use xlink:href="#'+id+'"/></svg>'
function render(name, w, h, defs, body) {
  const svg = '<svg xmlns="http://www.w3.org/2000/svg" xmlns:xlink="http://www.w3.org/1999/xlink" width="'+w+
    '" height="'+h+'"><defs>'+defs+'</defs>'+body+'</svg>'
  run('rsvg-convert', ['-o', output(name+'.png')], svg)
}
const rect = (x,y,w,h,color,r=0) =>
  `<rect x="${x}" y="${y}" width="${w}" height="${h}" rx="${r}" fill="${color}"/>`
const text = (x,y,value,size,color,weight=700,anchor='middle') =>
  `<text x="${x}" y="${y}" font-family="Lato, sans-serif" font-weight="${weight}" font-size="${size}" fill="${color}" text-anchor="${anchor}">${value}</text>`

// Static proof sheets only. All application resources are read-only.
const names = ['float','peek','boo','giggle','shy','tender','poof','sleep']
const labels = ['Flotación','Asomado','¡Bu!','Risa','Timidez','Cariño','Desaparición','Sueño']
const ages = ['baby','adult']
const spanish = ['Bebé','Adulto']
const cell = 512
const order = [0,1,2,3,4,5,7,6]
// Horizontal centre of the brooch in the unscaled drawing. Keep the cape out of pivot calculations.
const pivots = [[226,662,1092,1544,225,658,1537,1094],[194,621,1076,1513,190,618,1509,1050]]
const data = [[],[]]
const defs = []
const mask = file => magick(file,'-alpha','extract','-depth','8','gray:-')
function bounds(pixels,w,h,x0,y0,cut=16) {
  let left=w, top=h, right=-1, bottom=-1, opaque=0
  for(let y=0;y<h;y++) for(let x=0;x<w;x++){
    const value=pixels[(y0+y)*w*4+x0+x]
    if(value < cut) continue
    if(value>=200) opaque++
    left=Math.min(x,left); top=Math.min(y,top)
    right=Math.max(x,right); bottom=Math.max(y,bottom)
  }
  assert(right>=left && bottom>=top)
  assert(opaque>0.045*w*h, 'Empty or incomplete source: '+opaque)
  return {left,top,bottom:bottom+1,width:right-left+1,height:bottom-top+1,
    gap:Math.min(left,top,w-1-right,h-1-bottom)}
}
const position = (i,s) => [i%4*s,Math.floor(i/4)*s]
for (const [j,age] of ages.entries()) {
  const art=output('ilusionista-'+age+'.png')
  assert.equal(magick('identify','-format','%wx%h',art).toString(),'1774x887')
  const baseArgs=['(']
  let sheet=''
  // Use FlightFrames.bloop and FlightFrames.decode, including adult F6 fallback and old masks.
  for (const [i,name] of names.entries()){
    const source=j && name==='poof'?'float':name
    const file='app/src/main/res/drawable-nodpi/bloop_'+age+'_2d_'+source+'.png'
    baseArgs.push('(',file)
    const cut={baby_poof:'182x768+586+0',adult_peek:'270x768+0+0',adult_tender:'288x768+480+0'}[age+'_'+source]
    if(cut) baseArgs.push('-region',cut,'-channel','A','-evaluate','set','0','+channel','+region')
    baseArgs.push('-resize','384x384',')')
    if(i===3) baseArgs.push('+append',')','(')
  }
  const base=output('base-'+age+'.png')
  magick(...baseArgs,'+append',')','-append',base)
  const baseAlpha=mask(base)
  const cooked=magick(art,'-channel','A','-fx','u.a<16/255?0:u.a','+channel','png:-')
  const alpha=run('magick',['png:-','-alpha','extract','-depth','8','gray:-'],cooked)
  for(const [i,index] of order.entries()){
    const x0=Math.round(index%4*443.5), y0=index<4?0:444
    let x1=1774,y1=887,x2=0,y2=0
    for(let y=y0;y<Math.min(887,y0+443);y++) for(let x=x0;x<x0+443;x++){
      if(alpha[1774*y+x]<16) continue
      x1=Math.min(x,x1); y1=Math.min(y,y1); x2=Math.max(x,x2); y2=Math.max(y,y2)
    }
    const rawGap=Math.min(x1-x0,y1-y0,442-x2+x0,442-y2+y0)
    assert(rawGap>=6,age+' '+names[i]+' raw gap '+rawGap)
    const [x,y]=position(i,cell)
    const dx=x+256-pivots[j][i],dy=y+Math.round(256-(y1+y2+1)/2)
    sheet+='<svg x="'+x+'" y="'+y+'" width="512" height="512" overflow="hidden"><svg x="'+(x0+dx-x)+'" y="'+(y0+dy-y)+'" width="443" height="443" viewBox="'+x0+' '+y0+' 443 443" overflow="hidden"><use xlink:href="#src"/></svg></svg>'
    const ref=bounds(baseAlpha,384,384,...position(i,384))
    data[j].push({source:index,ref,rawGap,rawHeight:y2-y1+1,rawWidth:x2-x1+1})
  }
  const final=output('prueba-'+age+'.png')
  render('prueba-'+age,2048,1024,sprite('src',cooked,1774,887),sheet)
  defs.push(sprite('base'+j,readFileSync(base),1536,768),sprite('art'+j,readFileSync(final),2048,1024))
  const a=mask(final)
  const growth=j?1:.55
  const factor=j?1.31:1.44
  const extent=Math.max(...data[j].map(r=>Math.max(r.ref.width,r.ref.height)*2))
  for (const [i,row] of data[j].entries()){
    const box=bounds(a,cell,cell,...position(i,cell))
    const gap=bounds(a,cell,cell,...position(i,cell),1).gap
    assert(gap>=32,age+' '+names[i]+' gap '+gap)
    assert.equal(box.width,row.rawWidth)
    assert.equal(box.height,row.rawHeight)
    const home=290*growth*.8/(j?496:extent)*factor
    const desk=240*1.112*growth/768*factor
    Object.assign(row,{box,gap,home,desk,homePx:Math.round(box.height*home),desktopPx:Math.round(box.height*desk)})
  }
}
const ink='#201b36',cream='#fff8e9',gold='#ffd783',lilac='#d3c7f5'
const actor=(j,i,x,y,s)=>draw('art'+j,i,cell,x-256*s,y-256*s,s)
let proof=rect(0,0,1736,944,ink)+rect(12,512,1712,420,cream,22)
proof+=text(36,51,'Bloop Ilusionista',36,cream,900,'start')+text(1698,47,'PIXELPALS     /     VESTUARIO     01',16,gold,700,'end')
for (const [i,label] of labels.entries()){
  const x=168+i*202
  proof+=text(x,94,label,19,lilac)
  for (const [j,stage] of spanish.entries()){
    const row=data[j][i]
    for(const k of [0,1]){
      const y=(j?380:194)+k*420
      if(!i) proof+=text(26,y+5,stage,15,k?ink:gold,700,'start')
      proof+=actor(j,i,x,y,row.desk)
    }
  }
  assert(data[0][i].desktopPx<data[1][i].desktopPx*.75 && data[0][i].homePx<data[1][i].homePx*.75)
}
render('escritorio',1736,944,defs.join(''),proof)
for(const [j,stage] of spanish.entries()){
  let board=rect(0,0,1580,842,ink)
  board+=text(32,54,'Bloop Ilusionista   /   '+stage,33,cream,900,'start')+text(1546,50,'ORIGINAL    →    ILUSIONISTA',16,gold,700,'end')
  for(const [i,label] of labels.entries()){
    const row=data[j][i]
    const x=20+(i%4)*388,y=84+Math.floor(i/4)*372
    board+=rect(x,y,376,358,i%2?'#e7e2f6':cream,16)+text(x+21,y+34,'F'+i+'    '+label,18,ink,800,'start')
    const scale=j?.49:.47
    board+=draw('base'+j,i,384,x+86-192*scale,y+202-192*scale,scale)
    board+=actor(j,i,x+(j?241:263),y+202,j?.66:.65)
  }
  render('comparativa-'+ages[j],1580,842,defs.join(''),board)
}
const room=sprite('room',magick('app/src/main/assets/home3d/backdrops/bloop_cozy.webp','png:-'),1000,760)
const layer='<use xlink:href="#room"/>'
render('inicio',1000,760,defs.join('')+room,layer+actor(0,0,375,448,data[0][0].home)+actor(1,0,595,417,data[1][0].home))
let scenes=''
for(let i=0;i<8;i++){
  scenes+='<svg x="'+(i%4*420)+'" y="'+Math.floor(i/4)*380+'" width="420" height="380" viewBox="290 230 420 380" overflow="hidden">'+layer
  scenes+=rect(307,245,148,34,ink,17)+text(381,268,labels[i],17,cream)
  for(const j of [0,1]) scenes+=actor(j,i,j?562:388,j?436:467,data[j][i].home)
  scenes+='</svg>'
}
render('hogar',1680,760,defs.join('')+room,scenes)
// Check the finished boards too. Each cell should show the red ribbon or bow.
function checkCostume(file, width, centre) {
  const pixels=magick(output(file+'.png'),'-depth','8','rgb:-')
  for(const [j,rows] of data.entries()) for(const [i,row] of rows.entries()){
    const [cx,cy,scale]=centre(j,i,row)
    const radius=Math.ceil(90*scale)
    let red=0
    for(let y=cy-radius;y<cy+radius;y++) for(let x=cx-radius;x<cx+radius;x++){
      const n=(y*width+x)*3
      if(pixels[n]>130 && pixels[n+1]<90 && pixels[n+2]<130) red++
    }
    assert(red>30*scale*scale, file+' '+ages[j]+' '+names[i]+' missing costume')
  }
}
for(const k of [0,1]) checkCostume('escritorio',1736,(j,i,row)=>[168+i*202,(j?380:194)+k*420,row.desk])
checkCostume('hogar',1680,(j,i,row)=>[i%4*420+(j?272:98),Math.floor(i/4)*380+(j?206:237),row.home])
let csv='age,slot,pose,source_index,source_margin,proof_margin,width,height,home_px,desktop_px\n'
for(const [j,age] of ages.entries()) for(const [i,r] of data[j].entries()){
  csv+=[age,i,names[i],r.source,r.rawGap,r.gap,r.box.width,r.box.height,r.homePx,r.desktopPx].join(',')+'\n'
}
writeFileSync(output('medidas.csv'),csv)
console.log(csv)
