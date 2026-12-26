"""Check and compare fixed-step HomeSceneView renders. No activity or screen capture."""
import csv
import subprocess
from pathlib import Path
from tree_review import movie, CASES

OUT = Path(__file__).resolve().parents[2] / "artifacts" / "menta-piedra"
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
    poses = {int(r["pose"]) for r in rows if int(r["pose"]) >= 0}
    assert poses == {0, 4, 5, 6, 7, 8, 9, 10, 11}
    assert all(int(r["pose"]) in range(8, 12) for r in rows if r["phase"] == "BOARD")
    assert all(int(r["pose"]) in range(4, 8) for r in rows if r["phase"] == "DISMOUNT")
    baby = stage == "BABY"
    answered = next(i for i, r in enumerate(action) if r["answered"] == "true")
    offers = [i for i, r in enumerate(action) if r["offering"] == "true"]
    assert offers == list(range(offers[0], answered))
    assert all(r["answered"] == "true" for r in action[answered:])
    assert all(float(action[i]["reveal"]) == 1 for i in offers)
    assert float(action[0]["reveal"]) == float(action[-1]["reveal"]) == 0
    assert float(action[-1]["reply"]) >= 5.4
    contacts = [r for r in action if 2.27 <= float(r["reply"]) <= 3.04]
    assert len(contacts) >= 14

    def touches(row, landmark):
        return all(abs(float(row["wing" + axis]) - float(row[landmark + axis])) < .02 for axis in "XY")

    assert all(touches(r, "nose") for r in contacts)
    tail = [r for r in action if 1.01 <= float(r["reply"]) <= 1.34 and touches(r, "tail")]
    assert (len(tail) >= 5) if baby else not tail
    print(name, "nose", len(contacts), "tail", len(tail))
    movie(["-framerate", "20", "-i", str(folder / "%d.jpg")],
          ["-frames:v", str(len(rows))], CLIPS / f"{name}.mp4")
    return [stage, suit, len(rows), len(action), len(poses), len(contacts), len(tail), round(len(action) * .05, 2)]


def grid(still=None):
    inputs, filters = [], []
    for i, (stage, suit) in enumerate(CASES):
        title = ("Bebé" if stage == "BABY" else "Adulta") + "   /   " + ("Original" if suit == "BASE" else "Princesa")
        name = f"{stage}-{suit}"
        if still:
            folder = OUT / "raw" / name
            with (folder / "frames.csv").open() as source:
                frames = [r for r in csv.DictReader(source) if r["phase"] == "ACTION"]
            time = {"piedra": 1.20, "visita": 3.15, "nariz": 2.65}[still]
            frame = min(frames, key=lambda r: abs(float(r["reply" if still == "nariz" else "time"]) - time))
            inputs += ["-i", str(folder / (frame["n"] + ".jpg"))]
        else:
            # Align the four arrivals, leaving the full walk in each individual clip.
            with (OUT / "raw" / name / "frames.csv").open() as source:
                rows = list(csv.DictReader(source))
            arrival = next(int(r["n"]) for r in rows if r["phase"] == "BOARD")
            depart = next(int(r["n"]) for r in rows if r["phase"] == "RETURN")
            inputs += ["-ss", str((arrival - 9) * .05), "-t", str((depart - arrival + 18) * .05),
                       "-i", str(CLIPS / f"{name}.mp4")]
        filters.append(f"[{i}:v]crop=688:572:0:0,pad=692:620:2:46:color=0x1e2330,"
                       f"drawtext=fontfile=/usr/share/fonts/truetype/lato/Lato-Bold.ttf:text='{title}':"
                       f"fontsize=21:fontcolor=0xffe6bc:x=18:y=11[v{i}]")
    filters.append("[v0][v1][v2][v3]xstack=inputs=4:layout=0_0|w0_0|0_h0|w0_h0:shortest=0")
    graph = ["-filter_complex", ";".join(filters)]
    if still:
        subprocess.run(["ffmpeg", "-v", "error", "-y", *inputs, *graph,
                        "-frames:v", "1", "-q:v", "2", str(OUT / f"{still}.jpg")], check=True)
    else:
        movie(inputs, graph, OUT / "menta-piedra.mp4")


if __name__ == "__main__":
    CLIPS.mkdir(exist_ok=True)
    with (OUT / "medidas.csv").open("w") as stream:
        writer = csv.writer(stream)
        writer.writerow("etapa,ropa,muestras,muestras_accion,poses,nariz,cola,segundos_simulados_accion".split(","))
        for case in CASES:
            writer.writerow(render(*case))
    grid()
    grid("piedra")
    grid("visita")
    grid("nariz")
