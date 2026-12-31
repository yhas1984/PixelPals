"""Revisión local del prototipo. No inicia Android ni necesita un servidor web."""
import argparse
import base64
import hashlib
import json
import shutil
import subprocess
from pathlib import Path
from playwright.sync_api import sync_playwright

HERE = Path(__file__).resolve().parent
PROJECT = HERE.parents[3]
OUT = PROJECT / 'artifacts/corgi-bombero/movimiento'
ROOM = PROJECT / 'app/src/main/assets/home3d/backdrops/corgi_cozy.webp'
PAGES = ['index.html', 'movimiento.js', 'medidas.js', 'dibujo.js']
ORIGIN = 'http://pixelpals.invalid/'
FILES = [*(HERE / name for name in PAGES), ROOM, *HERE.parent.glob('poses-rescate-*.png'),
         *(HERE / 'arte').glob('*.png')]
ROUTES = {ORIGIN + str(path.relative_to(PROJECT)): path for path in FILES}


def inspect(page):
    page.wait_for_function('window.loaded')
    page.add_script_tag(path=str(HERE / 'pruebas.js'))
    report = page.evaluate('validate()')
    roots = report.pop('roots')
    (OUT / 'trayectorias').mkdir(exist_ok=True)
    for track in roots:
        (OUT / 'trayectorias' / (track['name'] + '.json')).write_text(json.dumps(track))
    report['views'] = 0
    for w, h in [(360, 760), (768, 1024), (1344, 1020)]:
        page.set_viewport_size(dict(width=w, height=h))
        for mode in ['marcha', 'giro', 'descanso', 'hueso']:
            page.locator(f'[data-mode={mode}]').click()
            for theme in ['noche', 'luz', 'hogar']:
                page.select_option('#theme', theme)
                for small in [False, True]:
                    for direction in [False, True]:
                        for key, value in [('#small', small), ('#reverse', direction)]:
                            if page.get_attribute(key, 'aria-pressed') != str(value).lower():
                                page.click(key)
                        page.evaluate("""() => {
                            const e=$('input');e.value=duration()/2;e.dispatchEvent(new Event('input'));
                        }""")
                        assert page.evaluate("""() => document.documentElement.scrollWidth <= innerWidth &&
                            !playing && canvas.getBoundingClientRect().right<=innerWidth &&
                            Number($('input').value) === duration()/2""")
                        report['views'] += 1
        page.screenshot(path=str(OUT / f'visor-{w}.png'), full_page=True)
    page.click('#marks')
    for speed in ['1', '.25']:
        page.select_option('#speed', speed)
        for mode in ['marcha', 'giro', 'descanso', 'hueso']:
            page.locator(f'[data-mode={mode}]').click()
            page.click('#run')
            page.wait_for_function("playing && timer>250")
            page.click('#run')
            assert page.evaluate("!playing && active('#marks')")
    report['playback'] = ['1x', '0.25x']
    return report


def render_movie(page):
    length = page.evaluate('total')
    frame_count = length // 20
    movie = OUT / 'corgi-bombero.mp4'
    cmd = ['ffmpeg', '-loglevel', 'error', '-y', '-f', 'image2pipe', '-vcodec', 'mjpeg',
           '-framerate', '50', '-i', 'pipe:0', '-an', '-c:v', 'libx264', '-crf', '16',
           '-preset', 'veryfast', '-pix_fmt', 'yuv420p', '-movflags', '+faststart', str(movie)]
    with subprocess.Popen(cmd, stdin=subprocess.PIPE) as encoder:
        for i in range(0, frame_count, 10):
            data = page.evaluate("""times => times.map(t=>{
                const [key]=chapter(t,'todo');
                const theme={marcha:'hogar',giro:'noche',descanso:'hogar',hueso:'luz'}[key];
                render(t,{theme});
                return canvas.toDataURL('image/jpeg',.955).split(',')[1];
            })""", list(range(20*i, min(length, 20*(i+10)), 20)))
            for jpeg in data:
                encoder.stdin.write(base64.b64decode(jpeg))
        encoder.stdin.close()
        assert encoder.wait() == 0
    streams = json.loads(subprocess.check_output(
        ['ffprobe', '-v', 'error', '-of', 'json', '-show_entries',
         'stream=codec_name,width,height,nb_frames,duration,r_frame_rate', str(movie)]))['streams']
    assert len(streams) == 1
    stream = streams[0]
    assert (stream['width'], stream['height'], stream['codec_name']) == (1280, 680, 'h264')
    assert int(stream['nb_frames']) == frame_count and stream['r_frame_rate'] == '50/1'
    assert float(stream['duration']) == length / 1000
    print(stream, flush=True)
    return stream


def export(page, report, movie):
    # En file:// Chrome protege la lectura de píxeles. Servimos solo los recursos
    # anteriores desde memoria mediante Playwright. La red permanece desactivada.
    def local(route):
        path = ROUTES.get(route.request.url)
        if path:
            route.fulfill(path=path)
        elif route.request.url == ORIGIN + 'favicon.ico':
            route.fulfill(status=204)
        else:
            route.abort()

    page.route('**/*', local)
    page.goto(ORIGIN + str((HERE / 'index.html').relative_to(PROJECT)))
    page.wait_for_function('window.loaded')
    page.add_script_tag(path=str(HERE / 'pruebas.js'))
    for theme in ['luz', 'noche']:
        data = page.evaluate("theme=>board(theme)", theme)
        (OUT / ('plancha-' + theme + '.png')).write_bytes(base64.b64decode(data))
    # Contar cambios del actor sobre un lienzo independiente, sin títulos ni reloj.
    report['distinct'] = page.evaluate("""() => {
        const c = document.createElement('canvas');
        c.width=520;c.height=380;
        const ctx=c.getContext('2d');
        const clips={marcha:[0,130,260,390], giro:[320,400,480,560,640,720,800],
                     descanso:[0,150,300,450,700,880,1100,1750,2500,4000],
                     hueso:[1040,1450,1560,1660,1730,1820,1900,2010,2080,2470]};
        const counts={};
        for (const [mode, times] of Object.entries(clips)) {
            for(const age of ['bebe','adulto']) for(const dir of [1,-1]){
                const frames = new Set();
                for(const t of times) {
                    ctx.clearRect(0,0,c.width,c.height);
                    ctx.save();ctx.translate(260,300);
                    actor(ctx,{...sample(age,mode,t,dir),dx:0,dy:0});
                    ctx.restore();frames.add(c.toDataURL());
                }
                if(frames.size!==times.length)throw Error('Pose repetida en '+mode);
                counts[[mode,age,dir].join('/')] = frames.size;
            }
        }
        return counts;
    }""")
    seen = set()
    for mode, ms in [('marcha', 260), ('giro', 560), ('descanso', 4000), ('hueso', 3910)]:
        data = page.evaluate("""([mode,t])=>{
          render(t,{mode,theme:mode==='descanso'?'hogar':'noche'});
          return canvas.toDataURL().split(',')[1];
        }""", [mode, ms])
        frame = base64.b64decode(data)
        (OUT / (mode + '.png')).write_bytes(frame)
        seen.add(hashlib.sha256(frame).hexdigest())
    assert len(seen) == 4
    if movie:
        report['movie'] = render_movie(page)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--video', action='store_true')
    args = parser.parse_args()
    OUT.mkdir(exist_ok=True, parents=True)
    errors = []
    with sync_playwright() as pw:
        browser = pw.chromium.launch(executable_path=shutil.which('google-chrome') or shutil.which('chromium'),
                                     args=['--disable-background-networking', '--disable-dev-shm-usage'])
        try:
            page = browser.new_context(offline=True, reduced_motion='reduce').new_page()
            page.on('pageerror', lambda e: errors.append(str(e)))
            page.on('requestfailed', lambda req: errors.append(req.url))
            page.on('console', lambda msg: errors.append(msg.text) if msg.type == 'error' else None)
            page.set_default_timeout(10000)
            page.goto((HERE / 'index.html').as_uri())
            report = inspect(page)
            print({k:v for k,v in report.items() if k != 'cases'}, flush=True)
            export(page, report, args.video)
            assert not errors, errors
            report['errors'] = errors
            (OUT / 'validacion.json').write_text(json.dumps(report, indent=2, ensure_ascii=False)+'\n')
        finally:
            browser.close()


if __name__ == '__main__':
    main()
