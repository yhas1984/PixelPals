"""Validate and play the four real Home view recordings. Retain the device timestamps."""
import csv
import math
import os
import subprocess
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2] / "artifacts"
OUT = ROOT / "lumi-arbol"
CLIPS = OUT / "clips"
CASES = [(stage, suit) for stage in ("BABY", "ADULT") for suit in ("BASE", "LOOK")]


def movie(inputs, filters, target):
    subprocess.run(["ffmpeg", "-v", "error", "-y", *inputs, *filters, "-an", "-c:v",
                    "libx264", "-threads", "4", "-pix_fmt", "yuv420p", "-preset", "veryfast",
                    "-crf", "16", "-movflags", "+faststart", str(target)], check=True)


def render(stage, suit):
    name = f"LUMI_{stage}_{suit}_home"
    folder = OUT / "raw" / name
    rows = list(csv.DictReader((folder / "frames.csv").open()))
    assert len(rows) == len(list(folder.glob("[0-9]*.jpg")))
    phases = list(dict.fromkeys(r["phase"] for r in rows if r["phase"] != "-"))
    assert phases == ["APPROACH", "BOARD", "ACTION", "DISMOUNT", "RETURN"]
    action = [r for r in rows if r["phase"] == "ACTION"]
    poses = list(dict.fromkeys(int(r["pose"]) for r in action))
    start = int(action[0]["ms"])
    assert "mueble=true care=true" in (folder / "done.txt").read_text()
    assert {0, 12, 13, 14, 16, 23, 24, 25, 26, 27, 36, 37, 38, 39} <= set(poses)
    contacts = [r for r in action if r["pose"] == "38"]
    offered = [r for r in action if r["offering"] == "true"]
    caught = [r for r in action if r["answered"] == "true"]
    assert contacts and offered and caught
    assert int(contacts[-1]["ms"]) < int(offered[0]["ms"]) < int(caught[0]["ms"])
    assert all(r["answered"] == "true" and r["offering"] == "false" for r in action[action.index(caught[0]):])
    def distance(row, a, b):
        return math.hypot(*(float(row[f"{a}_{axis}"]) - float(row[f"{b}_{axis}"]) for axis in "xy"))
    error = max(distance(r, "orb", "tip") for r in contacts)
    assert error < 1, (name, error)
    assert any(r["pose"] == "26" and distance(r, "star", "paw") < 1
               for r in caught if .33 < (float(r["progress"]) - float(caught[0]["progress"])) * 7.7 < .46)
    assert abs(int(action[-1]["x"]) - int(action[0]["x"])) <= 1
    print(name, "contact", contacts[0]["n"], "show", offered[0]["n"], "catch", caught[0]["n"], "poses", poses)
    dest = CLIPS / f"{stage}-{suit}"
    # The four clips start just before the first jump, with actual device sampling intervals.
    take = [r for r in rows if start - 1150 <= int(r["ms"]) <= int(action[-1]["ms"]) + 1350]
    with dest.with_suffix(".ffconcat").open("w") as playlist:
        for i, row in enumerate(take):
            dt = int(take[i+1]["ms"]) - int(row["ms"]) if i+1 < len(take) else 55
            playlist.write(f"file '{os.path.relpath(folder, CLIPS)}/{row['n']}.jpg'\n")
            playlist.write(f"duration {dt / 1000}\n")
    movie(["-f", "concat", "-safe", "0", "-i", str(dest.with_suffix(".ffconcat"))],
          ["-vf", "fps=30,pad=ceil(iw/2)*2:ceil(ih/2)*2"], dest.with_suffix(".mp4"))
    return [stage, suit, len(rows), len(action), len(poses), len(contacts), round(error, 4),
            round((int(caught[0]["ms"]) - int(offered[0]["ms"])) / 1000, 2),
            round((int(action[-1]["ms"]) - start) / 1000, 2)]


def grid(still=None):
    inputs, filters = [], []
    for i, (stage, suit) in enumerate(CASES):
        title = ("Bebé" if stage == "BABY" else "Adulto") + "   /   " + ("Original" if suit == "BASE" else "Guardián Astral")
        if still:
            folder = OUT / "raw" / f"LUMI_{stage}_{suit}_home"
            with (folder / "frames.csv").open() as source:
                frames = [r for r in csv.DictReader(source)
                          if (r["pose"] == "38" if still == "contacto" else r["offering"] == "true")]
            inputs += ["-i", str(folder / (frames[len(frames) // 2]["n"] + ".jpg"))]
        else:
            inputs += ["-i", str(CLIPS / f"{stage}-{suit}.mp4")]
        filters.append(f"[{i}:v]crop=660:446:0:76,pad=664:494:2:46:color=0x1e2330,"
                       f"drawtext=fontfile=/usr/share/fonts/truetype/lato/Lato-Bold.ttf:text='{title}':"
                       f"fontsize=21:fontcolor=0xffe6bc:x=18:y=11[v{i}]")
    filters.append("[v0][v1][v2][v3]xstack=inputs=4:layout=0_0|w0_0|0_h0|w0_h0:shortest=1")
    graph = ["-filter_complex", ";".join(filters)]
    if still:
        subprocess.run(["ffmpeg", "-v", "error", "-y", *inputs, *graph,
                        "-frames:v", "1", "-q:v", "2", str(OUT / f"{still}.jpg")], check=True)
    else:
        movie(inputs, graph, OUT / "lumi-arbol.mp4")


if __name__ == "__main__":
    CLIPS.mkdir(exist_ok=True)
    with (OUT / "medidas.csv").open("w") as stream:
        writer = csv.writer(stream)
        writer.writerow("etapa,ropa,muestras,muestras_accion,poses,muestras_contacto,desfase_maximo_unidades,hasta_toque_s,intervalo_s".split(","))
        for case in CASES:
            writer.writerow(render(*case))
    grid()
    grid("contacto")
    grid("estrella")
