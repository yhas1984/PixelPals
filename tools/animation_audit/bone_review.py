"""Validate and play the four real Home view recordings. Retain the device timestamps."""
import csv
import os
import subprocess
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2] / "artifacts"
OUT = ROOT / "hueso-fase2"
CLIPS = OUT / "clips"
CASES = [(stage, suit) for stage in ("BABY", "ADULT") for suit in ("BASE", "LOOK")]


def movie(inputs, filters, target):
    subprocess.run(["ffmpeg", "-v", "error", "-y", *inputs, *filters, "-an", "-c:v",
                    "libx264", "-threads", "4", "-pix_fmt", "yuv420p", "-preset", "veryfast",
                    "-crf", "16", "-movflags", "+faststart", str(target)], check=True)


def render(stage, suit):
    name = f"CORGI_{stage}_{suit}_home"
    folder = OUT / "raw" / name
    rows = list(csv.DictReader((folder / "frames.csv").open()))
    assert len(rows) == len(list(folder.glob("[0-9]*.jpg")))
    phases = list(dict.fromkeys(r["phase"] for r in rows if r["phase"] != "-"))
    assert phases == ["APPROACH", "BOARD", "ACTION", "DISMOUNT", "RETURN"]
    action = [r for r in rows if r["phase"] == "ACTION"]
    poses = list(dict.fromkeys(int(r["pose"]) for r in action))
    start = int(action[0]["ms"])
    assert "mueble=true care=true" in (folder / "done.txt").read_text()
    assert {0, 3, 10, 11, 12, 13, 20, 21, 22} <= set(poses)
    assert (2 in poses) == (stage == "BABY")
    grip = [r for r in action if r["held"] == "true"]
    offered = [r for r in grip if r["offering"] == "true"]
    assert grip[0]["pose"] == grip[-1]["pose"] == "3"
    assert len(grip) == action.index(grip[-1]) - action.index(grip[0]) + 1
    assert all(r["pose"] == "22" for r in offered)
    assert any(r["answered"] == "true" and float(r["tug"]) > .8 for r in offered)
    assert action[-1]["held"] == "false"
    assert abs(int(action[-1]["x"]) - int(action[0]["x"])) <= 1
    print(name, "bite", grip[0]["n"], "show", offered[0]["n"], "release", grip[-1]["n"], "poses", poses)
    dest = CLIPS / f"{stage}-{suit}"
    # The four clips start just before sniffing, with actual device sampling intervals.
    take = [r for r in rows if -880 <= int(r["ms"]) - start <= 10500]
    with dest.with_suffix(".ffconcat").open("w") as playlist:
        for i, row in enumerate(take):
            dt = int(take[i+1]["ms"]) - int(row["ms"]) if i+1 < len(take) else 55
            playlist.write(f"file '{os.path.relpath(folder, CLIPS)}/{row['n']}.jpg'\n")
            playlist.write(f"duration {dt / 1000}\n")
    movie(["-f", "concat", "-safe", "0", "-i", str(dest.with_suffix(".ffconcat"))],
          ["-vf", "fps=30,pad=ceil(iw/2)*2:ceil(ih/2)*2"], dest.with_suffix(".mp4"))
    return [stage, suit, len(rows), len(action), len(poses), len(grip),
            round((int(offered[-1]["ms"]) - int(offered[0]["ms"])) / 1000, 2),
            round((int(action[-1]["ms"]) - start) / 1000, 2)]


def grid():
    inputs, filters = [], []
    for i, (stage, suit) in enumerate(CASES):
        title = ("Cachorro" if stage == "BABY" else "Adulto") + "   /   " + ("Original" if suit == "BASE" else "Explorador")
        inputs += ["-i", str(CLIPS / f"{stage}-{suit}.mp4")]
        filters.append(f"[{i}:v]crop=650:356:0:180,pad=654:404:2:46:color=0x1e2330,"
                       f"drawtext=fontfile=/usr/share/fonts/truetype/lato/Lato-Bold.ttf:text='{title}':"
                       f"fontsize=21:fontcolor=0xffe6bc:x=18:y=11[v{i}]")
    filters.append("[v0][v1][v2][v3]xstack=inputs=4:layout=0_0|w0_0|0_h0|w0_h0:shortest=1")
    movie(inputs, ["-filter_complex", ";".join(filters)], OUT / "hueso-corgi.mp4")


if __name__ == "__main__":
    CLIPS.mkdir(exist_ok=True)
    with (OUT / "medidas.csv").open("w") as stream:
        writer = csv.writer(stream)
        writer.writerow("etapa,ropa,muestras,muestras_accion,poses,muestras_con_hueso,invitacion_s,intervalo_s".split(","))
        for case in CASES:
            writer.writerow(render(*case))
    grid()
