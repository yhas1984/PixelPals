"""Lee las hojas originales de Bombero y registra las cajas de apoyo del visor."""
import json
from pathlib import Path
import numpy as np
from PIL import Image

HERE = Path(__file__).resolve().parent
SHEETS = {"base": (3, 2), "giro-i": (3, 2), "gestos": (3, 2),
          "marcha-d": (2, 2), "marcha-i": (2, 2), "reposo-d": (3, 3), "reposo-i": (3, 3)}


def measure(path, cols, rows, split=None):
    with Image.open(HERE / path) as im:
        assert im.mode == 'RGBA' and im.width % cols == 0
        side = im.width // cols
        assert side * rows == im.height
        alpha = np.asarray(im)[:, :, 3]

    cells = []
    for i in range(cols * rows):
        x, y = i % cols * side, i // cols * side
        width = side
        if split:
            x, width = (0, split) if not i % cols else (split, alpha.shape[1] - split)
        a = alpha[y:y + side, x:x + width]
        edge = int(max(a[[0, -1], :].max(), a[:, [0, -1]].max()))
        assert edge < 8, (path, i, edge)
        top, left = np.nonzero(a >= 8)
        margin = int(min(top.min(), left.min(), side-1-top.max(), width-1-left.max()))
        v, u = np.nonzero(a >= 96)
        cells.append(dict(x=x, y=y, w=width, l=int(u.min()), t=int(v.min()), r=int(u.max()+1),
                          b=int(v.max()+1), edge=edge, margin=margin))
    print(path, side, ' | '.join(f"{p['l']},{p['t']}..{p['r']},{p['b']}" for p in cells))
    return dict(src=path, side=side, cells=cells)


if __name__ == '__main__':
    data = {}
    for age in ['adulto', 'bebe']:
        data[age] = {key: measure(f'../poses-rescate-{age}.png' if key == 'base'
                                 else f'arte/{age}-{key}.png', *grid)
                     for key, grid in SHEETS.items()}
    data['comun'] = {'frente': measure('arte/frente.png', 2, 2),
                     'reverso': measure('arte/reverso.png', 2, 2, split=665)}
    cells = [c for sheets in data.values() for s in sheets.values() for c in s["cells"]]
    print(len(cells), 'celdas · margen mínimo', min(c['margin'] for c in cells),
          '· alfa máximo en borde', max(c['edge'] for c in cells))
    (HERE / 'medidas.js').write_text('const sheets = ' + json.dumps(data, ensure_ascii=False) + ';\n')
