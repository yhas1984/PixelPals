"""Check and compare fixed-step HomeSceneView renders. No activity or screen capture."""
import csv
import subprocess
from pathlib import Path
from tree_review import movie, CASES

OUT = Path(__file__).resolve().parents[2] / "artifacts" / "diablillo-caja"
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
    assert {0, 1, 2, 3, 4, 6, 7, 9, 5 if baby else 8} == poses
    answered = next(i for i, r in enumerate(action) if r["answered"] == "true")
    offers = [i for i, r in enumerate(action) if r["offering"] == "true"]
    assert offers == list(range(offers[0], answered))
    assert all(r["answered"] == "true" for r in action[answered:])
    assert all(float(action[i]["lid"]) == 1 for i in offers)
    for endpoint in (action[0], action[-1]):
        assert float(endpoint["spring"]) == float(endpoint["lid"]) == 0 and endpoint["pose"] == "0"
    assert max(abs(float(action[0][axis]) - float(action[-1][axis])) for axis in ("x", "y")) < .1
    assert float(action[-1]["reply"]) >= 3.36
    assert max(float(r["spring"]) for r in action) > 1.1
    assert float(action[-1]["turns"]) == (1 if baby else 2)
    assert all((r["flying"] == "true") == (.26 <= float(r["reply"]) <= 1.98) for r in action)
    impact = min(action[answered:], key=lambda row: abs(float(row["reply"]) - 1.09))
    assert abs(float(impact["reply"]) - 1.09) < .032
    assert impact["pose"] == ("5" if baby else "8") and impact["flying"] == "true"
    for r in action:
        if .6 <= float(r["time"]) <= 1.74 or 2.32 <= float(r["time"]) <= 2.48:
            assert r["pose"] == "2"
    print(name, "poses", sorted(poses), "reply", round(float(action[-1]["reply"]), 2))
    movie(["-framerate", "20", "-i", str(folder / "%d.jpg")],
          ["-frames:v", str(len(rows))], CLIPS / f"{name}.mp4")
    return [stage, suit, len(rows), len(action), len(poses), 1 if baby else 2, round(len(action) * .05, 2)]


def grid(still=None):
    inputs, filters = [], []
    for i, (stage, suit) in enumerate(CASES):
        title = ("Bebé" if stage == "BABY" else "Adulto") + "   /   " + ("Original" if suit == "BASE" else "Pirata")
        name = f"{stage}-{suit}"
        if still:
            folder = OUT / "raw" / name
            with (folder / "frames.csv").open() as source:
                frames = [r for r in csv.DictReader(source) if r["phase"] == "ACTION"]
            time = {"manivela": .92, "sorpresa": 3.20, "rebote": 1.09}[still]
            frame = min(frames, key=lambda r: abs(float(r["reply" if still == "rebote" else "time"]) - time))
            inputs += ["-i", str(folder / (frame["n"] + ".jpg"))]
        else:
            # Align the four arrivals, leaving the full walk in each individual clip.
            with (OUT / "raw" / name / "frames.csv").open() as source:
                rows = list(csv.DictReader(source))
            arrival = next(int(r["n"]) for r in rows if r["phase"] == "BOARD")
            depart = next(int(r["n"]) for r in rows if r["phase"] == "RETURN")
            inputs += ["-ss", str((arrival - 9) * .05), "-t", str((depart - arrival + 18) * .05),
                       "-i", str(CLIPS / f"{name}.mp4")]
        filters.append(f"[{i}:v]crop=572:520:0:40,pad=576:568:2:46:color=0x1e2330,"
                       f"drawtext=fontfile=/usr/share/fonts/truetype/lato/Lato-Bold.ttf:text='{title}':"
                       f"fontsize=21:fontcolor=0xffe6bc:x=18:y=11[v{i}]")
    filters.append("[v0][v1][v2][v3]xstack=inputs=4:layout=0_0|w0_0|0_h0|w0_h0:shortest=0")
    graph = ["-filter_complex", ";".join(filters)]
    if still:
        subprocess.run(["ffmpeg", "-v", "error", "-y", *inputs, *graph,
                        "-frames:v", "1", "-q:v", "2", str(OUT / f"{still}.jpg")], check=True)
    else:
        movie(inputs, graph, OUT / "diablillo-caja.mp4")


if __name__ == "__main__":
    CLIPS.mkdir(exist_ok=True)
    with (OUT / "medidas.csv").open("w") as stream:
        writer = csv.writer(stream)
        writer.writerow("etapa,ropa,muestras,muestras_accion,poses,vueltas,segundos_simulados_accion".split(","))
        for case in CASES:
            writer.writerow(render(*case))
    grid()
    grid("manivela")
    grid("sorpresa")
    grid("rebote")
