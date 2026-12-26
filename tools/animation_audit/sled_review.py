"""Check and compare fixed-step HomeSceneView renders. No activity or screen capture."""
import csv
import subprocess
from pathlib import Path
from tree_review import movie, CASES

OUT = Path(__file__).resolve().parents[2] / "artifacts" / "yuki-trineo"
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
    baby = stage == "BABY"
    assert {0, 1, 3, 4, 5, 6, 7, 8, 9, 11} <= poses
    assert (2 in poses) == baby
    boost = next(i for i, r in enumerate(action) if r["boosted"] == "true")
    offers = [i for i, r in enumerate(action) if r["offering"] == "true"]
    assert offers == list(range(offers[0], boost))
    assert all(r["boosted"] == "true" for r in action[boost:])
    mounted = [r for r in action if r["mounted"] == "true"]
    assert len(mounted) > 100 and mounted == action[:len(mounted)]
    padding = 290 * .04 * (.74 if baby else 1)
    for r in mounted:
        assert abs(float(r["seatY"]) - float(r["y"]) + padding) < .02
        assert abs(float(r["seatX"]) - float(r["x"])) < .02
    assert all(float(a["railX"]) <= float(b["railX"]) + .01 for a, b in zip(mounted, mounted[1:]))
    flight = [r for r in action if 0 < float(r["flight"]) < 1]
    heights = [636 - float(r["railY"]) for r in flight]
    assert len(flight) >= 17 and max(heights) > (175 if baby else 205)
    assert heights[0] < heights[5] and heights[-1] < heights[-6]
    assert all(float(a["railX"]) < float(b["railX"]) for a, b in zip(flight, flight[1:]))
    assert all(float(r["railY"]) == 636 for r in action if 4.8 < float(r["time"]) < 5.4)
    assert all(float(r["x"]) > 830 for r in action if float(r["time"]) > 7)
    assert abs(float(action[-1]["railX"]) - 164) < .1
    print(name, "poses", sorted(poses), "peak", round(max(heights)), "flight", len(flight))
    movie(["-framerate", "20", "-i", str(folder / "%d.jpg")],
          ["-frames:v", str(len(rows))], CLIPS / f"{name}.mp4")
    return [stage, suit, len(rows), len(action), len(poses), len(flight), round(max(heights), 1), round(len(action) * .05, 2)]


def grid(still=None):
    inputs, filters = [], []
    for i, (stage, suit) in enumerate(CASES):
        title = ("Bebé" if stage == "BABY" else "Adulto") + "   /   " + ("Original" if suit == "BASE" else "Aviador")
        name = f"{stage}-{suit}"
        if still:
            folder = OUT / "raw" / name
            with (folder / "frames.csv").open() as source:
                frames = [r for r in csv.DictReader(source) if r["phase"] == "ACTION"]
            time = {"cima": .68, "salto": 3.85, "frenada": 4.65}[still]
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
        filters.append(f"[{i}:v]scale=680:516,pad=684:564:2:46:color=0x1e2330,"
                       f"drawtext=fontfile=/usr/share/fonts/truetype/lato/Lato-Bold.ttf:text='{title}':"
                       f"fontsize=21:fontcolor=0xffe6bc:x=18:y=11[v{i}]")
    filters.append("[v0][v1][v2][v3]xstack=inputs=4:layout=0_0|w0_0|0_h0|w0_h0:shortest=0")
    graph = ["-filter_complex", ";".join(filters)]
    if still:
        subprocess.run(["ffmpeg", "-v", "error", "-y", *inputs, *graph,
                        "-frames:v", "1", "-q:v", "2", str(OUT / f"{still}.jpg")], check=True)
    else:
        movie(inputs, graph, OUT / "yuki-trineo.mp4")


if __name__ == "__main__":
    CLIPS.mkdir(exist_ok=True)
    with (OUT / "medidas.csv").open("w") as stream:
        writer = csv.writer(stream)
        writer.writerow("etapa,ropa,muestras,muestras_accion,poses,vuelo,altura_sobre_pista,segundos_simulados_accion".split(","))
        for case in CASES:
            writer.writerow(render(*case))
    grid()
    grid("cima")
    grid("salto")
    grid("frenada")
