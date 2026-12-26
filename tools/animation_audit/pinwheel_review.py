"""Check and compare fixed-step HomeSceneView renders. No activity or screen capture."""
import csv
import subprocess
from pathlib import Path
from tree_review import movie, CASES

OUT = Path(__file__).resolve().parents[2] / "artifacts" / "taro-molinillo"
CLIPS = OUT / "clips"


def render(stage, suit):
    name = f"{stage}-{suit}"
    folder = OUT / "raw" / name
    with (folder / "frames.csv").open() as source:
        rows = list(csv.DictReader(source))
    assert len(rows) == len(list(folder.glob("[0-9]*.jpg")))
    assert all(int(r["n"]) == i and int(r["ms"]) == (i + 1) * 50 for i, r in enumerate(rows))
    phases = list(dict.fromkeys(r["phase"] for r in rows))
    assert phases in (["APPROACH", "ACTION", "END"], ["ACTION", "END"])
    action = [r for r in rows if r["phase"] == "ACTION"]
    poses = list(dict.fromkeys(int(r["pose"]) for r in action))
    assert {0, 12, 13, 16, 24, 25, 27, 28, 36, 37, 39} <= set(poses)
    if stage == "BABY":
        assert [p for p in poses if 17 <= p <= 23] == list(range(17, 24))
    else:
        assert {29, 38} <= set(poses) and 19 not in poses
    assert len({(r["hub_x"], r["hub_y"]) for r in rows}) == 1
    assert len({r["y"] for r in action}) == 1
    assert all(r["pose"] == "16" for r in action if 0 < float(r["puff"]) < 1)
    turned = next(r for r in action if float(r["rotation"]) != 0)
    assert 0 < float(turned["puff"]) < 1
    answered = next(i for i, r in enumerate(action) if r["answered"] == "true")
    assert action[answered-1]["offering"] == "true"
    assert all(r["offering"] == "false" and r["answered"] == "true" for r in action[answered:])
    angles = [abs(float(r["rotation"])) for r in rows]
    assert angles == sorted(angles)
    assert abs(float(action[answered-1]["rotation"])) == (360 if stage == "BABY" else 720)
    assert angles[-1] == (1080 if stage == "BABY" else 1440)
    assert abs(float(action[0]["x"]) - float(action[-1]["x"])) < .1
    print(name, "poses", poses, "turns", angles[-1] / 360)
    movie(["-framerate", "20", "-i", str(folder / "%d.jpg")],
          ["-frames:v", str(len(rows))], CLIPS / f"{name}.mp4")
    return [stage, suit, len(rows), len(action), len(poses), int(angles[-1] / 360),
            round(len(action) * .05, 2)]


def grid(still=None):
    inputs, filters = [], []
    for i, (stage, suit) in enumerate(CASES):
        title = ("Bebé" if stage == "BABY" else "Adulto") + "   /   " + ("Original" if suit == "BASE" else "Jardinero")
        name = f"{stage}-{suit}"
        if still:
            folder = OUT / "raw" / name
            with (folder / "frames.csv").open() as source:
                frames = [r for r in csv.DictReader(source) if r["phase"] == "ACTION"]
            time = {"soplo": 1.15, "invitacion": 2.63, "respuesta": 3.91}[still]
            frame = min(frames, key=lambda r: abs(float(r["time"]) - time))
            inputs += ["-i", str(folder / (frame["n"] + ".jpg"))]
        else:
            # Align the four arrivals, leaving the full walk in each individual clip.
            with (OUT / "raw" / name / "frames.csv").open() as source:
                arrival = next(int(r["n"]) for r in csv.DictReader(source) if r["phase"] == "ACTION")
            inputs += ["-ss", str(max(0, arrival - 18) * .05), "-i", str(CLIPS / f"{name}.mp4")]
        filters.append(f"[{i}:v]crop=510:382:22:326,pad=514:430:2:46:color=0x1e2330,"
                       f"drawtext=fontfile=/usr/share/fonts/truetype/lato/Lato-Bold.ttf:text='{title}':"
                       f"fontsize=21:fontcolor=0xffe6bc:x=18:y=11[v{i}]")
    filters.append("[v0][v1][v2][v3]xstack=inputs=4:layout=0_0|w0_0|0_h0|w0_h0:shortest=0")
    graph = ["-filter_complex", ";".join(filters)]
    if still:
        subprocess.run(["ffmpeg", "-v", "error", "-y", *inputs, *graph,
                        "-frames:v", "1", "-q:v", "2", str(OUT / f"{still}.jpg")], check=True)
    else:
        movie(inputs, graph, OUT / "taro-molinillo.mp4")


if __name__ == "__main__":
    CLIPS.mkdir(exist_ok=True)
    with (OUT / "medidas.csv").open("w") as stream:
        writer = csv.writer(stream)
        writer.writerow("etapa,ropa,muestras,muestras_accion,poses,vueltas,segundos_simulados_accion".split(","))
        for case in CASES:
            writer.writerow(render(*case))
    grid()
    grid("soplo")
    grid("invitacion")
    grid("respuesta")
