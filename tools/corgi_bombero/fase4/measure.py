"""Sólo lectura de píxeles. Escribe el análisis de los candidatos, sin cambiar el arte."""
import csv
from pathlib import Path
import numpy as np
from PIL import Image

root = Path(__file__).resolve().parents[3]
doc = root/'docs/companion/corgi-bombero'
src = root/'build/corgi-bombero/fase4/encode'
totals = {}
scaled_sizes = {}
with (doc/'fase-4/calidad.csv').open('w', newline='') as stream:
    writer = csv.writer(stream, lineterminator='\n')
    writer.writerow('age bank side quality phase3Bytes webpBytes psnrVisibleDb p99AlphaWeighted margin maxBorderAlpha'.split())
    for age, native in [('bebe',176),('adulto',208)]:
        for bank in ('movimiento','cuidados','opuesto','salto','salto-i'):
            original = doc / f'fase-3/{bank}-{age}.png'
            for size, levels in [(native,(84,90,94)), (256,(90,))]:
                name = f'{age}-{bank}-{size}'
                a = np.array(Image.open(src/f'{name}.png'))
                height,width,_ = a.shape
                assert height%size==width%size==0 and a.shape[-1]==4
                cells = a[:,:,3].reshape(height//size,size,width//size,size).transpose(0,2,1,3).reshape(-1,size,size)
                used = cells.max(axis=(1,2))>32
                assert used.sum()=={'movimiento':23,'cuidados':24}.get(bank,9)
                if size == native:
                    bounds = []
                    for cell in cells[used]:
                        cy, cx = np.where(cell >= 16)
                        bounds.append((np.ptp(cx)+1, np.ptp(cy)+1))
                    scaled_sizes[age,bank] = np.array(bounds) * (256 / size)
                _,y,x=np.where(cells>=16)
                margin=min(x.min(),y.min(),size-1-x.max(),size-1-y.max())
                edge=max(cells[:,[0,-1],:].max(),cells[:,:,[0,-1]].max())
                assert margin>=4 and edge<8,(name,margin,edge)
                visible=a[:,:,3]>0
                fg=a[visible].astype('float32')
                for level in levels:
                    file=src/f'{name}-{level}.webp'
                    b=np.array(Image.open(file))
                    assert np.array_equal(a[:,:,3], b[:,:,3]),file
                    delta=(fg[:,:3]-b[visible,:3])*fg[:,3:]/255.
                    psnr=10*np.log10(255**2/(delta*delta).mean())
                    p99=np.percentile(np.max(np.abs(delta),axis=1),99)
                    writer.writerow((age,bank,size,level,original.stat().st_size,file.stat().st_size,
                                     round(psnr,2),round(p99,2),margin,edge))
                    totals.setdefault((level, size==256),[]).append((file.stat().st_size,psnr,p99))
for age, bank in scaled_sizes:
    if age == 'adulto':
        small = scaled_sizes['bebe',bank] * .73
        big = scaled_sizes[age,bank]
        assert np.all(small < big), (bank, np.argwhere(small >= big))
        print(bank, 'parejas con menor alto y ancho en bebé', len(small))
for key,t in totals.items():
    print(key,'bytes',sum(r[0] for r in t),'media dB',round(np.mean([r[1] for r in t]),2),'peor p99',max(r[2] for r in t))
