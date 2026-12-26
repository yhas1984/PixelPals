"""Check and compare fixed-step HomeSceneView renders. No activity or screen capture."""
import csv
import subprocess
from pathlib import Path
from tree_review import movie, CASES

OUT = Path(__file__).resolve().parents[2] / "artifacts" / "tela-telar"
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
    assert {0, 1, 20, 22, 24, 25, 26, 27, 28, 29, 30, 31, 34} <= poses
    baby = stage == "BABY"
    answered = next(i for i, r in enumerate(action) if r["answered"] == "true")
    offers = [i for i, r in enumerate(action) if r["offering"] == "true"]
    assert offers == list(range(offers[0], answered))
    assert all(r["answered"] == "true" for r in action[answered:])
    stitches = [float(r["stitch"]) for r in action]
    assert stitches == sorted(stitches) and stitches[0] == 0
    assert all(stitches[i] == 1 for i in offers)
    assert float(action[-1]["reply"]) >= 2.90
    lift = [float(r["lift"]) for r in action]
    jumps = sum(a == 0 and b > 0 for a, b in zip(lift, lift[1:]))
    assert jumps == (2 if baby else 1)
    assert max(lift[:answered]) == lift[-1] == 0
    assert 77 <= max(lift) <= 84 if baby else 130 <= max(lift) <= 138
    assert (max(abs(float(r["roll"])) for r in action) >= 359) != baby
    radius = 118 if baby else 155
    support = 380 - .42 * radius
    for row in action:
        if float(row["stitch"]) < 1:
            continue
        sag = float(row["sag"]) * (1 - ((support - 380) / 190) ** 2)
        height = float(row["lift"])
        expected = support + (-height if height > 0 else sag)
        assert abs(float(row["x"]) - 500) < .02
        assert abs(float(row["y"]) - expected) < .02
    print(name, "jumps", jumps, "peak", max(lift))
    movie(["-framerate", "20", "-i", str(folder / "%d.jpg")],
          ["-frames:v", str(len(rows))], CLIPS / f"{name}.mp4")
    return [stage, suit, len(rows), len(action), len(poses), jumps, round(max(lift), 1), round(len(action) * .05, 2)]


def grid(still=None):
    inputs, filters = [], []
    for i, (stage, suit) in enumerate(CASES):
        title = ("Bebé" if stage == "BABY" else "Adulta") + "   /   " + ("Original" if suit == "BASE" else "Costurera")
        name = f"{stage}-{suit}"
        if still:
            folder = OUT / "raw" / name
            with (folder / "frames.csv").open() as source:
                frames = [r for r in csv.DictReader(source) if r["phase"] == "ACTION"]
            time = {"seda": 1.87, "corazon": 6.87, "salto": .70 if stage == "BABY" else .95}[still]
            frame = min(frames, key=lambda r: abs(float(r["reply" if still == "salto" else "time"]) - time))
            inputs += ["-i", str(folder / (frame["n"] + ".jpg"))]
        else:
            # Align the four arrivals, leaving the full approach in each individual clip.
            with (OUT / "raw" / name / "frames.csv").open() as source:
                rows = list(csv.DictReader(source))
            arrival = next(int(r["n"]) for r in rows if r["phase"] == "BOARD")
            depart = next(int(r["n"]) for r in rows if r["phase"] == "RETURN")
            inputs += ["-ss", str((arrival - 9) * .05), "-t", str((depart - arrival + 18) * .05),
                       "-i", str(CLIPS / f"{name}.mp4")]
        filters.append(f"[{i}:v]scale=800:608:flags=lanczos,pad=804:656:2:46:color=0x1e2330,"
                       f"drawtext=fontfile=/usr/share/fonts/truetype/lato/Lato-Bold.ttf:text='{title}':"
                       f"fontsize=21:fontcolor=0xffe6bc:x=18:y=11[v{i}]")
    filters.append("[v0][v1][v2][v3]xstack=inputs=4:layout=0_0|w0_0|0_h0|w0_h0:shortest=0")
    graph = ["-filter_complex", ";".join(filters)]
    if still:
        subprocess.run(["ffmpeg", "-v", "error", "-y", *inputs, *graph,
                        "-frames:v", "1", "-q:v", "2", str(OUT / f"{still}.jpg")], check=True)
    else:
        movie(inputs, graph, OUT / "tela-telar.mp4")


if __name__ == "__main__":
    CLIPS.mkdir(exist_ok=True)
    with (OUT / "medidas.csv").open("w") as stream:
        writer = csv.writer(stream)
        writer.writerow("etapa,ropa,muestras,muestras_accion,poses,saltos,altura,segundos_simulados_accion".split(","))
        for case in CASES:
            writer.writerow(render(*case))
    grid()
    grid("seda")
    grid("corazon")
    grid("salto")
