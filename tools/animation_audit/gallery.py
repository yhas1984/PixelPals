"""Produce a local, offline side-by-side player for the OnePlus recordings."""
import json
from measure import RAW, ROOT, PETS, GESTURES, read

names = "Corgi Ginger Lumi Moki Taro Patito Bloop Ángel Diablillo Yuki Menta Tela".split()
looks = ["Explorador", "Coquette", "Guardián Astral", "Ninja de Bambú", "Jardinero", "Marinero", "Ilusionista", "Mensajero Celestial", "Pirata", "Aviador", "Princesa", "Costurera"]
actions = ["Disco", "Trepador", "Árbol dorado", "Terrario", "Regadera", "Estanque", "Farol", "Arpa", "Caja sorpresa", "Trineo", "Piedra", "Telar"]
pets = dict(zip(PETS, zip(names, looks, actions)))
notes = dict(zip(PETS, [
    ["Sigue el hocico cuando sube el disco. Compara la pose 2 de bebé y adulto.", "Fíjate en las patas que siguen en posición de apoyo y en la respuesta secundaria de las orejas."],
    ["Referencia de control. Sigue los apoyos entre plataformas y la pata que activa el pompón.", "Observa la posición agachada y la cola durante los cambios de dirección."],
    ["Compara el recorrido del orbe con el encendido del árbol.", "Distingue los efectos mágicos de la postura de las patas."],
    ["Busca dónde se agarra al borde durante la subida.", "Compara la lengua al tocar y al mantener. Mira las patas al soltar."],
    ["Observa la distancia entre el asa y el hocico mientras cae el agua.", "En bebé, avanza por muestras durante el vaivén y compara el caparazón con la posición de la ventana."],
    ["Compara la entrada en el agua y la remada con y sin gorro.", "Observa cuánto se mueven las alas al invertir la dirección."],
    ["Sigue la mirada al salir la luz del farol.", "Fíjate en el contorno al frenar y en la chistera durante el giro."],
    ["Busca el instante en que la mano alcanza una cuerda y empieza la vibración.", "Compara la orientación de las alas en los dos sentidos del movimiento."],
    ["Busca el contacto con la tapa y la reacción al muelle.", "Observa la postura frontal y la posición de la cola durante el arrastre."],
    ["Compara la inclinación del cuerpo al acelerar el trineo y al detenerse.", "La cara cambia. Comprueba si también cambia la inclinación al invertir el movimiento."],
    ["Sigue el apoyo de la cola al subir a la piedra y al bajar.", "Compara la alternancia de las dos poses con el instante en que el dedo cambia de dirección."],
    ["Sigue el hilo desde las patas hasta el telar.", "Compara el ritmo del balanceo con los cambios de dirección del dedo."],
]))
if GESTURES:
    tips = [
        "Separa la mirada del toque, la preparación de la pulsación y la recogida de patas en el aire.",
        "Compara la cola y la recogida de las patas al inclinarse cuando cambia la dirección.",
        "Lumi se gira y levanta una pata hacia el orbe tras varias inversiones.",
        "Distingue la lengua al tocar y el agarre al mantener. Activa la trayectoria para ver la vuelta a la pared.",
        "Taro se protege en el caparazón al moverse. Para que asome necesita una pausa de más de 420 ms.",
        "Patito alterna las alas con el movimiento y las deja extendidas al parar.",
        "Bloop mira de reojo y se ríe cuando detecta el vaivén.",
        "Ángel compensa con aleteos breves y extiende las alas cuando se detiene.",
        "Diablillo da dos pequeños impulsos verticales sin girar sobre sí mismo.",
        "Yuki se tambalea y parpadea después de varias inversiones.",
        "Menta cambia de dirección y recorre las poses de ondulación según la distancia.",
        "Tela se balancea y recoge el hilo. Activa la trayectoria para ver el regreso al borde.",
    ]
    for pet, tip in zip(PETS, tips):
        notes[pet][1] = tip
    notes["CORGI"][0] = "Tras la caricia y el disco, salta a Pulsación para comparar el agarre, el vaivén y el apoyo."
data = {}
for m in json.loads((ROOT/"cases.json").read_text()):
    key = m["case"]
    if key.startswith("replay_"):
        continue
    rows = read(RAW/key)
    trail = [[int(r["ms"]),r["gesture"],r["phase"],r["pose"],int(r["x"]),int(r["y"]),float(r["rotation"]),r["state"]] for r in rows]
    data[key] = dict(trail=trail, marks=m["markers"], seconds=m["duration"], width=int(rows[0]["view_width"]), care=(RAW/key/"care.jpg").is_file())
    if GESTURES and key.startswith("TELA_") and (ROOT/"confirm"/key/"care.jpg").is_file():
        data[key]["retest"] = True
html = r'''<!doctype html><html lang="es"><meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>PixelPals · Estudio de movimiento</title>
<style>
*{box-sizing:border-box}body{background:#12151e;color:#f1f0eb;font:16px/1.45 system-ui,sans-serif;margin:0}main{width:min(1200px,96%);margin:26px auto 60px}h1{font-size:clamp(26px,4vw,40px);margin:4px 0 15px;letter-spacing:-.04em}p{color:#bac2ce;margin:10px 0}header,.bar,nav,footer{display:flex;align-items:center;gap:8px;flex-wrap:wrap}header{justify-content:space-between;color:#91dcc9;font-size:12px;letter-spacing:.13em;text-transform:uppercase}button,select{background:#252b3a;color:inherit;border:1px solid #40485a;padding:9px 13px;border-radius:8px;font:inherit;cursor:pointer}button:hover,select:hover{border-color:#9bdccb}button.sel,#play{background:#a2e3cb;color:#152523;border-color:transparent;font-weight:650}button[disabled]{opacity:.35}a{color:#a7e8d5}nav{margin:12px 0}.controls{border-radius:16px;background:#1a1f2c;padding:14px}.sp{flex:1}.duo{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:14px;margin:12px 0}article{background:#26253a;overflow:hidden;border:1px solid #3c4355;border-radius:14px}article .bar{background:#1d2330;padding:10px 14px;min-height:44px}article a,footer a{font-size:13px;text-decoration:none}video{display:block;width:100%;aspect-ratio:640/486;object-fit:contain}small{font-size:13px;color:#c0c6d4}.read{display:grid;gap:3px;grid-template-columns:1fr auto;align-items:center;padding:11px 14px;background:#1d2330;font-variant-numeric:tabular-nums}.track{position:relative;width:38px;height:76px;background:#151921;border:1px solid #778091;border-radius:7px;grid-area:1/2/3/3}.dot{position:absolute;height:7px;width:7px;transform:translate(-50%,-50%);border-radius:50%;background:#a2e3cb}#line{width:100%;accent-color:#a2e3cb}#steps button{font-size:14px;padding:7px 10px}.clock{font-variant-numeric:tabular-nums;font-size:14px}footer{margin-top:24px;border-top:1px solid #40485a;padding:14px 0;gap:25px}summary{cursor:pointer;color:#dae6df}#status{color:#ffcb98} [hidden]{display:none!important}
@media(max-width:720px){.duo{gap:5px}.read{font-size:12px;padding:8px}.read small{font-size:11px}.track{width:24px;height:52px}button,select{font-size:14px;padding:7px}article .bar{padding:7px;font-size:14px}article a{font-size:12px}nav{gap:5px}}
.field{position:relative;overflow:hidden}.map .field{background:#26253a;aspect-ratio:1080/2412;margin:auto;width:min(95%,260px);border-inline:1px dashed #716f8b}
.map .field video{position:absolute;aspect-ratio:1;transform:translate(-50%,-50%);width:var(--width);top:var(--y);left:var(--x)}
.map article{background:#1c1b2d}#cue{color:#f6dfa2}
</style>
<main><header><b>PixelPals · Fase 0</b><span id="summary"></span></header>
<h1>Estudio de movimiento</h1>
<div class="bar"><select id="pet" aria-label="Mascota"></select><select id="age" aria-label="Etapa"><option value="BABY">Bebé</option><option value="ADULT">Adulto</option></select><button id="home">Inicio</button><button id="desktop">Escritorio</button><span class="sp"></span><button id="next">Siguiente mascota →</button></div>
<p id="status"></p><label id="trackMode" hidden><input type="checkbox" id="map"> Ver la trayectoria sobre un fondo neutro</label><div class="duo"></div>
<div class="controls"><div class="bar"><button id="play">Reproducir</button><button id="prev" title="Retroceder una muestra">−1</button><button id="step" title="Avanzar una muestra">+1</button><span class="clock" id="clock"></span><span class="sp"></span>
<select id="speed" aria-label="Velocidad"><option value="1">Normal</option><option value=".5">Mitad</option><option value=".25">Cámara lenta · ¼</option></select></div>
<input id="line" aria-label="Posición en la grabación" type="range" min="0" max="1" step=".001" value="0">
<nav id="steps"></nav></div>
<p id="cue"></p><p id="note"></p>
<details><summary>Cómo leer las grabaciones</summary>
<p>Se enviaron gestos reproducibles a las vistas Android del OnePlus. Cada botón busca el inicio del gesto en los dos vídeos. Los tiempos pueden diferir ligeramente por las reacciones autónomas. Usa −1 y +1 para revisar muestras alrededor de un contacto.</p>
<p>Los números indican el fotograma base del atlas cuando está disponible. Un mismo fotograma puede tener movimientos de orejas, patas o efectos secundarios. Los nombres indican clips que pueden contener varias poses. La reproducción utiliza los tiempos registrados. No mide los FPS de la pantalla.</p>
<p>El panel de cuidados y la nube son vistas distintas. La ventana grabada se centra en el cuerpo. Abrir la nube, mantener la pulsación y probar el vaivén son acciones consecutivas. El tramo de suelta dura un segundo antes de volver a agarrar y lanzar. El último tramo observa 1,3 segundos y puede terminar aún en vuelo.</p></details>
<footer><a href="live.csv">Mediciones en CSV</a><a href="marks.csv">Tiempos de cada gesto</a><a id="sheet">Fotogramas de las cuatro variantes</a><span class="sp"></span><small>OnePlus NE2213 · Copia de pruebas</small></footer></main>
<script>
const data=__DATA__, pets=__PETS__, notes=__NOTES__, el=id=>document.getElementById(id);
const labels={idle:'Inicio del clip',tap:'Toque',stroke:'Caricia',afterStroke:'Tras la caricia',visit:'Acercamiento',action:'Contacto',returned:'Regreso',hold:'Pulsación',releaseHold:'Fin de pulsación',drag:'Arrastre',carry:'En el aire',shake:'Vaivén',still:'Pausa',release:'Suelta',fling:'Lanzamiento',landing:'Tras lanzar'};
const phases={BOARD:'Entrada',ACTION:'Acción',DISMOUNT:'Salida',RETURN:'Regreso',APPROACH:'Acercamiento',COIL:'Preparación',COIL_LOW:'Preparación',COIL_MID:'Preparación',COIL_TOP:'Preparación',ASCEND_LOW:'Primer salto',ASCEND_MID:'Segundo salto',ASCEND_TOP:'Tercer salto',LAND_LOW:'Plataforma baja',LAND_MID:'Plataforma central',LAND_TOP:'Plataforma alta',PERCH:'Arriba',DESCEND:'Bajada',LAND_FLOOR:'Aterrizaje'};
const pet=el('pet'), age=el('age'), bar=el('line'), play=el('play'), speed=el('speed');
for(const [id,p] of Object.entries(pets))pet.add(new Option(p[0],id));
let host='home', panels=[], running=false;
el('summary').textContent=Object.keys(data).length+' grabaciones · OnePlus';
function pause(){panels.forEach(p=>p.v.pause());running=false;play.textContent='Reproducir'}
function move(f){pause();panels.forEach(p=>p.v.currentTime=Math.max(0,Math.min(p.d.seconds-.03,f(p))));paint()}
function sample(p){const a=p.d.trail,t=p.v.currentTime*1000;let j=a.findIndex(r=>r[0]>t);return j<0?a.length-1:Math.max(0,j-1)}
function paint(){
 const main=panels[0];if(!main)return;
 bar.value=main.v.currentTime;el('clock').textContent=main.v.currentTime.toFixed(2)+' / '+main.d.seconds.toFixed(2)+' s';
 if(running&&panels.every(p=>p.v.ended))pause();
 panels.forEach(p=>{
 const r=p.d.trail[sample(p)];
 if(host=='desktop'){
  p.v.style.setProperty('--x',100*(r[4]+120)/1080+'%');
  p.v.style.setProperty('--y',100*(r[5]+120)/2412+'%');
  p.v.style.setProperty('--width',100*p.d.width/1080+'%');
 }
 p.box.querySelector('.state').textContent=phases[r[2]]||labels[r[1]];
 p.box.querySelector('small').textContent=p.v.currentTime.toFixed(2)+' s'+(r[3]=='-'?'':'  ·  '+(isNaN(+r[3])?'Clip ':'Pose ')+r[3])+(host=='desktop'?'  ·  X '+r[4]+'  Y '+r[5]:'');
 const dot=p.box.querySelector('.dot');dot.style.left=Math.max(6,Math.min(94,100*(r[4]+120)/1080))+'%';dot.style.top=Math.max(5,Math.min(95,100*(r[5]+120)/2412))+'%';
 });
}
function load(){
 pause();panels=[];const duo=document.querySelector('.duo');duo.replaceChildren();el('steps').replaceChildren();el('status').textContent='';
 el('home').disabled=!data[[pet.value,age.value,'BASE','home'].join('_')];
 if(el('home').disabled)host='desktop';
 const pick=pets[pet.value];el('home').className=host=='home'?'sel':'';el('desktop').className=host=='desktop'?'sel':'';
 el('trackMode').hidden=host!='desktop';
 el('sheet').href='sheets/'+pet.value+(__GESTURES__ && host=='home'?'_home':'')+'.jpg';
 for(const suit of ['BASE','LOOK']){
 const key=[pet.value,age.value,suit,host].join('_'), d=data[key];
 if(!d){el('status').textContent='Grabación pendiente de verificación';continue}
 const box=document.createElement('article');
 box.innerHTML='<div class="bar"><b></b><span class="sp"></span><a class="care" target="_blank">Cuidado</a><a class="clip" target="_blank">MP4 ↗</a></div><video muted playsinline preload="auto"></video><div class="read"><span class="state"></span><small></small><div class="track"><i class="dot"></i></div></div>';
 box.querySelector('b').textContent=suit=='BASE'?'Original':pick[1];
 box.querySelector('.care').hidden=!d.care;box.querySelector('.care').href='raw/'+key+'/care.jpg';
 if(d.retest){
   const link=box.querySelector('.care');link.hidden=false;link.href='confirm/'+key+'/care.jpg';link.textContent='Caricia tras el ajuste';
 }
 box.querySelector('.track').hidden=host!='desktop';
 const v=box.querySelector('video'); v.src='clips/'+key+'.mp4';v.muted=true;
 const field=document.createElement('div');field.className='field';v.replaceWith(field);field.appendChild(v);
 v.onerror=()=>el('status').textContent='Abre el visor en un navegador compatible con vídeo H.264 o usa el enlace MP4.';
 box.querySelector('.clip').href=v.src;
 panels.push({v,d,box});duo.appendChild(box);
 }
 if(!panels.length)return;
 bar.max=panels[0].d.seconds;bar.value=0;
 el('cue').textContent=notes[pet.value][host=='home'?0:1];
 if(__GESTURES__ && pet.value==='CORGI' && host==='desktop')el('cue').textContent+=' El primer clip de bebé conserva el arranque anterior. Las cuatro repeticiones posteriores comienzan en el suelo.';
 if(__GESTURES__ && pet.value==='TELA' && host==='home')el('cue').textContent+=' La captura de la caricia corresponde a la repetición con la estantería detrás de Tela.';
 const marks=host=='home'?['idle','stroke','visit','action','returned','hold','drag','shake','release']:['idle','tap','hold','drag','carry','shake','release','fling','landing'];
 for(const key of marks){let b=document.createElement('button');b.textContent=key=='action'?pick[2]:labels[key];b.onclick=()=>move(p=>p.d.marks[key]||0);el('steps').appendChild(b)}
 el('note').textContent=host=='home'?'Observa los apoyos, el contacto con el objeto y la vuelta a la posición inicial. El enlace Cuidado muestra el panel que se abrió al tocar a la mascota.':'La cámara sigue la ventana de la mascota. El punto verde indica su posición aproximada en el escritorio. Observa si cambia la postura al invertir la dirección.';
 setTracking();
}
function setTracking(){
 const follow=host=='desktop' && el('map').checked;
 document.querySelector('.duo').classList.toggle('map',follow);
 if(host=='desktop')el('note').textContent=follow?'Posición lógica reconstruida sobre un fondo neutro a partir de las muestras de la ventana. El trazado no reproduce la frecuencia de refresco del lanzador. Para comparar los apoyos, desactiva la trayectoria.':'La cámara sigue la ventana de la mascota. El punto verde indica su posición aproximada en el escritorio. Observa si cambia la postura al invertir la dirección.';
 paint()
}
el('map').onchange=setTracking;
play.onclick=async()=>{if(running){pause();return}if(panels.some(p=>p.v.ended))move(()=>0);running=true;play.textContent='Pausa';try{await Promise.all(panels.map(p=>{p.v.playbackRate=+speed.value;return p.v.play()}))}catch(e){pause()}};
bar.oninput=()=>{const t=+bar.value;move(()=>t)};
for(const [id,n] of [['prev',-1],['step',1]])el(id).onclick=()=>move(p=>p.d.trail[Math.max(0,Math.min(p.d.trail.length-1,sample(p)+n))][0]/1000+.002);
speed.onchange=()=>panels.forEach(p=>p.v.playbackRate=+speed.value);
for(const s of ['home','desktop'])el(s).onclick=()=>{host=s;load()};
pet.onchange=age.onchange=load;el('next').onclick=()=>{pet.selectedIndex=(pet.selectedIndex+1)%pet.length;load()};
load();setInterval(()=>{if(running)paint()},45);
</script></html>'''
if GESTURES:
    html = html.replace("Fase 0", "Fase 1").replace("Estudio de movimiento", "Gestos de las mascotas")
    html = html.replace("let host='home'", "let host='desktop'")
    html = html.replace('href="live.csv"', 'href="desktop.csv"')
    html = html.replace("Tiempos de cada gesto", "Tiempos de Corgi, Moki y Tela")
    html = html.replace("El tramo de suelta dura un segundo antes de volver a agarrar y lanzar. El último tramo observa 1,3 segundos y puede terminar aún en vuelo.",
                        "Inicio se grabó para Corgi, Moki y Tela. El escritorio se grabó para las doce mascotas. La cámara no incluye capas auxiliares como el hilo de Tela. El aterrizaje puede continuar después del vídeo.")
html = html.replace("__GESTURES__",json.dumps(GESTURES))
(ROOT/"index.html").write_text(html.replace("__DATA__",json.dumps(data,separators=(",",":"))).replace("__PETS__",json.dumps(pets,ensure_ascii=False)).replace("__NOTES__",json.dumps(notes,ensure_ascii=False)))
