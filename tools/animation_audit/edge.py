"""Positions around the largest lateral step after release. Uses only logical window data."""
from measure import RAW, ROOT, STAGES, SUITS, read


def plot():
    width, height = 1030, 674
    rows = [f'<svg xmlns="http://www.w3.org/2000/svg" width="{width}" height="{height}" viewBox="0 0 {width} {height}" role="img" aria-labelledby="title description">',
            '<title id="title">El salto al borde de Moki y Tela</title>',
            '<desc id="description">La posición horizontal cambia entre 361 y 420 píxeles en un intervalo de 54 a 62 milisegundos.</desc>',
            '<rect width="100%" height="100%" fill="#151925" rx="18"/>',
            '<g font-family="DejaVu Sans, sans-serif" fill="#f3f5ff" font-size="16">']
    def label(x,y,s,size=16,color='#e2e8f4',bold='400'):
        rows.append(f'<text x="{x}" y="{y}" fill="{color}" font-size="{size}" font-weight="{bold}">{s}</text>')
    label(35,47,'Al soltar en el centro del escritorio',28,'#ffffff','700')
    label(35,78,'Posición horizontal de la ventana en las dos muestras consecutivas con mayor cambio tras la suelta.')
    label(35,119,'Especie y etapa',15,'#99b6ca')
    label(298,119,'Borde izquierdo',15,'#99b6ca')
    label(618,119,'Centro',15,'#99b6ca')
    label(735,119,'X inicial y final',15,'#99b6ca')
    label(892,119,'Intervalo',15,'#99b6ca')
    n=0
    for pet,look in [('MOKI','Ninja'),('TELA','Costurera')]:
        for age in STAGES:
            for suit in SUITS:
                key='_'.join((pet,age,suit,'desktop'))
                r=read(RAW/key)
                a,b=max(((a,b) for a,b in zip(r,r[1:]) if b['gesture']=='release'),
                        key=lambda pair:abs(int(pair[1]['x'])-int(pair[0]['x'])))
                x0,x1=int(a['x']),int(b['x'])
                y=157+54*n+(18 if n>=4 else 0)
                c='#ffc47d' if n<4 else '#91e1cd'
                tag=pet.capitalize()+' · '+('bebé' if age=='BABY' else 'adulto' if n<4 else 'adulta')
                label(35,y+6,tag+' · '+('original' if suit=='BASE' else look))
                start=301+x0*.84
                end=301+x1*.84
                rows.extend([f'<path d="M {start} {y} H {end+9}" stroke="{c}" stroke-width="2.5"/>',
                             f'<path d="M {end} {y} l 13 -7 v 14 z" fill="{c}"/>',
                             f'<circle cx="{start}" cy="{y}" r="5" fill="{c}"/>'])
                label(735,y+6,f'{x0} → {x1} px',17,c,'600')
                label(895,y+6,str(int(b["ms"])-int(a["ms"]))+' ms')
                n+=1
    label(35,609,'Cada línea une dos posiciones registradas. El recorrido intermedio se desconoce.',15,'#bdc9dc')
    label(35,641,'OnePlus NE2213   /   PixelPals   /   Fase 0   /   lateral.csv',14,'#99b6ca')
    (ROOT/'borde.svg').write_text('\n'.join(rows+['</g></svg>']))


if __name__=="__main__":
    plot()
