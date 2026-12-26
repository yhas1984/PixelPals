"""Check and compare fixed-step HomeSceneView renders. No activity or screen capture."""
import csv
import subprocess
from pathlib import Path
from tree_review import movie, CASES

OUT = Path(__file__).resolve().parents[2] / "artifacts" / "patito-estanque"
CLIPS = OUT / "clips"


def render(stage, suit):
    name = f"{stage}-{suit}"
    folder = OUT / "raw" / name
    with (folder / "frames.csv").open() as source:
        rows = list(csv.DictReader(source))
    assert len(rows) == len(list(folder.glob("[0-9]*.jpg")))
    assert all(int(r["n"]) == i and int(r["ms"]) == (i + 1) * 50 for i, r in enumerate(rows))
    phases = [r["phase"] for r in rows]
    assert list(dict.fromkeys(phases)) == ["APPROACH", "BOARD", "ACTION", "DISMOUNT", "RETURN", "DONE"]
    assert phases == sorted(phases, key=phases.index)
    action = [r for r in rows if r["phase"] == "ACTION"]
    poses = set(int(r["pose"]) for r in action)
    assert set(range(8)) <= poses and 9 in poses
    turns = [r for prev, r in zip(action, action[1:]) if prev["left"] != r["left"]]
    assert len(turns) == 1 and float(turns[0]["depth"]) > .99
    answered = next(i for i, r in enumerate(action) if r["answered"] == "true")
    assert action[answered-1]["offering"] == "true"
    assert all(r["offering"] == "false" and r["answered"] == "true" for r in action[answered:])
    jumps = [r for prev, r in zip(action, action[1:])
             if prev["airborne"] == "false" and r["airborne"] == "true"]
    assert len(jumps) == (2 if stage == "BABY" else 1)
    assert all(r["answered"] == "true" for r in jumps)
    for segment in ("BOARD", "DISMOUNT"):
        assert {4, 6, 7, 8, 9} <= {int(r["pose"]) for r in rows if r["phase"] == segment}
    assert max(abs(float(action[0][axis]) - float(action[-1][axis])) for axis in ("x", "y")) < 4
    print(name, "poses", sorted(poses), "jumps", len(jumps))
    movie(["-framerate", "20", "-i", str(folder / "%d.jpg")],
          ["-frames:v", str(len(rows))], CLIPS / f"{name}.mp4")
    return [stage, suit, len(rows), len(action), len(poses), len(jumps), round(len(action) * .05, 2)]


def grid(still=None):
    inputs, filters = [], []
    for i, (stage, suit) in enumerate(CASES):
        title = ("Bebé" if stage == "BABY" else "Adulto") + "   /   " + ("Original" if suit == "BASE" else "Marinero")
        name = f"{stage}-{suit}"
        if still:
            folder = OUT / "raw" / name
            with (folder / "frames.csv").open() as source:
                frames = [r for r in csv.DictReader(source) if r["phase"] == "ACTION"]
            time = {"nado": .65, "burbuja": 3.44, "salto": 3.99}[still]
            frame = min(frames, key=lambda r: abs(float(r["time"]) - time))
            inputs += ["-i", str(folder / (frame["n"] + ".jpg"))]
        else:
            # Align the four arrivals, leaving the full walk in each individual clip.
            with (OUT / "raw" / name / "frames.csv").open() as source:
                rows = list(csv.DictReader(source))
            arrival = next(int(r["n"]) for r in rows if r["phase"] == "BOARD")
            depart = next(int(r["n"]) for r in rows if r["phase"] == "RETURN")
            inputs += ["-ss", str((arrival - 9) * .05), "-t", str((depart - arrival + 18) * .05),
                       "-i", str(CLIPS / f"{name}.mp4")]
        filters.append(f"[{i}:v]crop=508:494:0:24,pad=512:542:2:46:color=0x1e2330,"
                       f"drawtext=fontfile=/usr/share/fonts/truetype/lato/Lato-Bold.ttf:text='{title}':"
                       f"fontsize=21:fontcolor=0xffe6bc:x=18:y=11[v{i}]")
    filters.append("[v0][v1][v2][v3]xstack=inputs=4:layout=0_0|w0_0|0_h0|w0_h0:shortest=0")
    graph = ["-filter_complex", ";".join(filters)]
    if still:
        subprocess.run(["ffmpeg", "-v", "error", "-y", *inputs, *graph,
                        "-frames:v", "1", "-q:v", "2", str(OUT / f"{still}.jpg")], check=True)
    else:
        movie(inputs, graph, OUT / "patito-estanque.mp4")


if __name__ == "__main__":
    CLIPS.mkdir(exist_ok=True)
    with (OUT / "medidas.csv").open("w") as stream:
        writer = csv.writer(stream)
        writer.writerow("etapa,ropa,muestras,muestras_accion,poses,saltos,segundos_simulados_accion".split(","))
        for case in CASES:
            writer.writerow(render(*case))
    grid()
    grid("nado")
    grid("burbuja")
    grid("salto")
