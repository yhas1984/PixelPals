// Offline character rig. Distances in a 160-unit cell. x=0 on the centre line,
// y=153 at ground contact. Front legs 0, rear legs 3 on either side as seen by the viewer.
import { execFileSync } from 'node:child_process'
import { readFileSync } from 'node:fs'
import assert from 'node:assert/strict'
import { magick, slices } from './sheets.mjs'

const {sin,cos,PI,round,max,min,hypot}=Math
const TAU=2*PI
export function pose(age,key){
  const baby=age==='baby', motion=key[0]==='M', i=Number(key.slice(1)), k=i%4
  let face=0, tilt=0, rise=0, glance=0, rock=0, turn=0, stride=0, step=0
  let curl=0, gather=0, reach=0
  if(motion){
    if(i<4){
      face=[0,1,0,0][k]
      tilt=[0,1,-6,4][k]
      rise=[0,2,-1,-2][k]
      rock=[0,0,-2,2][k]
    }else if(i<20){
      const wall=i>=12&&i<16, roof=i>=16
      turn=wall?-90:roof?180:0
      face=2
      stride=1
      step=(i-4)/(wall||roof?4:8)
      rise=2.2*sin(2*TAU*step)
      rock=1.6*cos(TAU*step)
      glance=-5
      tilt=3*sin(TAU*step)
    }else if(i<32){
      const p=i-20
      gather=[.1,.42,.71,.95,.64,.36,.19,.38,.35,.58,.9,.99][p]
      rise=[0,-1,1,3,1,0,-1,0,-1,0,2,3][p]
      tilt=[0,3,5,0,-10,0,10,0,0,-5,0,2][p]
      rock=tilt*.57
      face=i===29?3:i===31?1:0
    }else if(i<36){
      rise=[1,5,9,3][k]
      rock=[1,3,4,0][k]
      tilt=[-2,2,8,2][k]
      face=[0,3,6,0][k]
      reach=[.42,.12,0,.1][k]
    }else{
      const p=baby?i-36:max(0,i-39)
      face=i===36?8:9
      rise=!baby&&i<39?[2,12,8][i-36]:[5,9,13,16][p]
      tilt=[2,5,9,13][p]
      curl=!baby&&i<39?[.12,.92,.44][i-36]:[.04,.24,.63,1][p]
    }
  }else{
    face=[4,5,7,0, 0,3,3,6, 3,1,7,0, 1,9,6,0, 8,9,9,9, 10,11,1,6][i]
    tilt=[-3,0,-5,2, -2,-5,-7,-5, 6,9,11,3, -6,-3,6,2, 0,4,9,14, 1,0,-4,5][i]
    rise=[9,2,0,0, 7,1,-1,1, 0,2,6,1, 0,3,2,0, 2,7,12,16, 5,-1,1,-2][i]
    rock=tilt*.47
    if(i<4)gather=[.15,.85,1,.15][i]
    if(i>=4&&i<8)reach=[0,.47,.86,1][k]
    if(i>=16&&i<20)curl=[.1,.3,.62,1][k]
    if(i===20||i===22)gather=.86
  }
  const hw=baby?107:93, hh=baby?98:89
  const headY=(baby?60:57)+rise
  const headX=glance+rock
  const bibW=baby?34:43, bibH=baby?35:39
  const bibX=rock+glance*.95
  const bibY=(baby?117:116)+rise*.58
  const legs=[]
  for(const s of [-1,1])for(let n=3;n>=0;n--){
    const phase=step*TAU+((n+(s<0?0:1))%2)*PI
    const lift=max(0,sin(phase))*stride
    const r=[7.8,9.3,9.1,8.7][n]
    // The feet move right on the planted half of a left-facing stride.
    let x=s*[10,30,49,64][n]+(s*[0,0,.4,2.1][n]+[2.7,2,1.55,1.65][n]*cos(phase))*stride
    let y=153-r-[0,0,6,16][n]-lift*10
    const fromX=bibX*.55+s*[13,20,25,30][n]
    const fromY=bibY+[6,1,-4,-10][n]
    let bend=[1,4,8,10][n]
    if(gather){
      x-=s*gather*[1,3,4,5][n]
      y-=gather*[14,0,1,-1][n]
      bend+=gather*3
    }
    if(reach){
      if(s>0 || n===3){
        y-=reach*(s>0?[10,24,34,48][n]:17)
        x+=s*reach*[5,7,5,0][n]
        bend-=reach*n
      }
    }
    if(curl){
      x-=s*curl*[1,4,7,9][n]
      y+=curl*[0,0,2,1][n]
      bend*=1-curl*.56
    }
    const midX=(x+fromX)*.5+s*(bend+2)
    const midY=(y+fromY)*.5-bend-6*lift-3*curl
    legs.push({n,s,r,fromX,fromY,midX,midY,x,y})
  }
  return {baby,face,headX,headY,hw,hh,bibX,bibY,bibW,bibH,tilt,turn,legs,curl}
}

// Bake a tapered, striped curved limb with a lit rounded toe. The centreline is
// a quadratic spline. Project its tube using the nearest sampled cross section.
function limb(buf,width,scale,leg,tipOnly=false){
  const {n,r,fromX,fromY,midX,midY,x,y}=leg
  const pad=14
  const x0=round((80+min(fromX,midX,x)-pad)*scale)
  const y0=round((min(fromY,midY,y)-pad)*scale)
  const w=round((80+max(fromX,midX,x)+pad)*scale)-x0
  const h=round((max(fromY,midY,y)+pad)*scale)-y0
  const depth=new Float32Array(w*h),pixel=new Int16Array(w*h)
  const samples=[]
  for(let j=0;j<=96;j++){
    const t=j/96,u=1-t
    const px=scale*(80+u*u*fromX+2*t*u*midX+t*t*x)-x0
    const py=scale*(u*u*fromY+2*t*u*midY+t*t*y)-y0
    const radius=scale*r*(1.095-.095*t+.076*sin(t*PI))
    const dx=u*(midX-fromX)+t*(x-midX),dy=u*(midY-fromY)+t*(y-midY)
    const len=hypot(dx,dy)||1
    samples.push([px,py,radius,dy/len,-dx/len])
    for(let b=round(py-radius);b<=py+radius;b++){
      const delta=radius*radius-(b-py)**2
      if(delta<0)continue
      const extent=Math.sqrt(delta)
      for(let a=round(px-extent);a<=px+extent;a++){
        const d=delta-(a-px)**2
        if(d>depth[b*w+a]){
          depth[b*w+a]=d
          pixel[b*w+a]=j
        }
      }
    }
  }
  for(let v=0;v<h;v++)for(let u=0;u<w;u++){
    const j=v*w+u
    if(!depth[j])continue
    const [px,py,rad,nx,ny]=samples[pixel[j]]
    const t=pixel[j]/96
    const dx=(u-px)/rad,dy=(v-py)/rad,z=Math.sqrt(depth[j])/rad
    const foot=hypot(u-x*scale-80*scale+x0,v-y*scale+y0)/(r*scale)
    if(tipOnly && foot>1.02)continue
    const a=(dx*nx+dy*ny)*1.19,b=(.56-t)*4.05
    const heart=(a*a+b*b-.4)**3-a*a*b*b*b<0
    const dark=t<.18||t>.81||heart
    const tip=foot<.74
    const light=(.39+.61*z-.15*dx-.17*dy)*(1-.19*(1-t))*(1-.027*n)
    const shine=tip ? 34*max(0,1-foot)+76*max(0,1-hypot(u-x*scale-80*scale+x0+rad*.28,v-y*scale+y0+rad*.31)/(rad*.31)) : 0
    const rim=foot>=.74&&foot<.86?.53:1
    const q=4*((y0+v)*width+x0+u)
    assert(x0+u>=0&&x0+u<width&&y0+v>=0&&y0+v<width,'limb outside cell')
    buf[q]=min(255,(tip?199:dark?153:241)*light*rim+shine)
    buf[q+1]=min(255,(tip?88:dark?48:191)*light*rim+shine)
    buf[q+2]=min(255,(tip?243:dark?213:273)*light*rim+shine)
    buf[q+3]=255
  }
}
function abdomen(buf,width,scale,p){
  for(let v=0;v<width;v++)for(let u=0;u<width;u++){
    const x=(u/scale-80-p.bibX*.55)/36,y=(v/scale-p.bibY)/23
    if(x*x+y*y>=1)continue
    const z=Math.sqrt(1-x*x-y*y)
    const lighting=.43+.53*z-.17*y-.13*x
    const q=(v*width+u)*4
    buf[q]=202*lighting
    buf[q+1]=127*lighting
    buf[q+2]=min(255,244*lighting)
    buf[q+3]=255
  }
}
function layer(buf,width,scale,img,x,y,w,h,angle){
  const c=cos(angle*PI/180),s=sin(angle*PI/180)
  for(let v=0;v<width;v++)for(let u=0;u<width;u++){
    const dx=(u+.5)/scale-80-x,dy=(v+.5)/scale-y
    const a=Math.floor((.5+(dx*c+dy*s)/w)*img.w)
    const b=Math.floor((.5+(dy*c-dx*s)/h)*img.h)
    if(a<0||a>=img.w||b<0||b>=img.h)continue
    const index=(b*img.w+a)*4
    const alpha=img.data[index+3]/255
    if(!alpha)continue
    const q=(v*width+u)*4
    const under=buf[q+3]/255*(1-alpha)
    for(let channel=0;channel<3;channel++){
      buf[q+channel]=round((alpha*img.data[index+channel]+under*buf[q+channel])/(alpha+under))
    }
    buf[q+3]=round((alpha+under)*255)
  }
}

export function createRig(art){
  const origin=JSON.parse(readFileSync(art+'/fuentes/origen.json'))
  const pieces={}
  for(const {file,threshold,role,grid} of origin.parts){
    const path=art+'/fuentes/'+file
    const [cols,rows]=grid.split('x').map(Number)
    const cells=slices(path,cols,rows,threshold)
    pieces[role]=cells.map(({x,y,w,h})=>({
      w,h,file,data:magick(path,'-crop',w+'x'+h+'+'+x+'+'+y,'+repage','-channel','A',
        '-level',round(threshold/2.55)+'%,99%','+channel','-depth','8','rgba:-')
    }))
  }
  return {
    source(age,key){
      const index=pose(age,key).face
      return {file:pieces[age][index].file,index}
    },
    cell(age,key,side){
      const p=pose(age,key)
      const width=480,scale=3
      const buf=Buffer.alloc(width*width*4)
      for(const leg of p.legs)if(leg.n>=2)limb(buf,width,scale,leg)
      abdomen(buf,width,scale,p)
      for(const leg of p.legs)if(leg.n<2)limb(buf,width,scale,leg)
      layer(buf,width,scale,pieces.bibs[p.baby?0:1],p.bibX,p.bibY,p.bibW,p.bibH,p.tilt*.28)
      for(const leg of p.legs)if(leg.n===0)limb(buf,width,scale,leg,true)
      layer(buf,width,scale,pieces[age][p.face],p.headX,p.headY,p.hw,p.hh,p.tilt)
      const fit=side===320?282:side
      return execFileSync('magick',['-size',width+'x'+width,'-depth','8','rgba:-',
        '-rotate',String(p.turn),'-filter','Mitchell','-resize',fit+'x'+fit,
        '-gravity','center','-background','none','-extent',side+'x'+side,'-depth','8','rgba:-'],
        {input:buf,env:{...process.env,MAGICK_THREAD_LIMIT:'1'}})
    }
  }
}
