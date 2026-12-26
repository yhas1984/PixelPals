"""Check and compare fixed-step HomeSceneView renders. No activity or screen capture."""
import csv
import subprocess
from pathlib import Path
from tree_review import movie, CASES

OUT = Path(__file__).resolve().parents[2] / "artifacts" / "moki-terrario"
CLIPS = OUT / "clips"


def render(stage, suit):
    name = f"{stage}-{suit}"
    folder = OUT / "raw" / name
    with (folder / "frames.csv").open() as source:
        rows = list(csv.DictReader(source))
    assert len(rows) == len(list(folder.glob("[0-9]*.jpg")))
    assert all(int(r["n"]) == i and int(r["ms"]) == (i + 1) * 50 for i, r in enumerate(rows))
    assert list(dict.fromkeys(r["phase"] for r in rows)) == ["APPROACH", "BOARD", "ACTION", "DISMOUNT", "RETURN"]
    action = [r for r in rows if r["phase"] == "ACTION"]
    poses = list(dict.fromkeys(int(r["pose"]) for r in action))
    assert {0, 4, 5, 6, 7, 8, 9, 10, 11, 13, 14, 15, 16, 18, 19} <= set(poses)
    grips = list(dict.fromkeys(int(r["grip"]) for r in action if int(r["grip"]) >= 0))
    assert grips == [0, 1, 2, 3]
    assert [int(r["pose"]) for r in action if int(r["pose"]) in range(13, 17)] == sorted(
        int(r["pose"]) for r in action if int(r["pose"]) in range(13, 17))
    assert all((r["striking"] == "true") == (r["pose"] in ("14", "15")) for r in action)
    answered = next(i for i, r in enumerate(action) if r["answered"] == "true")
    assert action[answered-1]["offering"] == "true"
    assert all(r["offering"] == "false" and r["answered"] == "true" for r in action[answered:])
    assert max(abs(float(action[0][axis]) - float(action[-1][axis])) for axis in ("x", "y")) < .1
    print(name, "poses", poses, "strike", [r["n"] for r in action if r["striking"] == "true"])
    start = max(0, int(action[0]["n"]) - 14)
    end = min(len(rows), int(action[-1]["n"]) + 23)
    movie(["-framerate", "20", "-start_number", str(start), "-i", str(folder / "%d.jpg")],
          ["-frames:v", str(end-start)], CLIPS / f"{name}.mp4")
    return [stage, suit, len(rows), len(action), len(poses), len(grips),
            sum(r["striking"] == "true" for r in action), len(action) * .05]


def grid(still=None):
    inputs, filters = [], []
    for i, (stage, suit) in enumerate(CASES):
        title = ("Bebé" if stage == "BABY" else "Adulto") + "   /   " + ("Original" if suit == "BASE" else "Ninja de Bambú")
        name = f"{stage}-{suit}"
        if still:
            folder = OUT / "raw" / name
            with (folder / "frames.csv").open() as source:
                frames = [r for r in csv.DictReader(source)
                          if (r["grip"] == "2" if still == "trepa" else r["pose"] == "14")]
            inputs += ["-i", str(folder / (frames[len(frames) // 2]["n"] + ".jpg"))]
        else:
            inputs += ["-i", str(CLIPS / f"{name}.mp4")]
        filters.append(f"[{i}:v]crop=574:500:0:0,pad=578:548:2:46:color=0x1e2330,"
                       f"drawtext=fontfile=/usr/share/fonts/truetype/lato/Lato-Bold.ttf:text='{title}':"
                       f"fontsize=21:fontcolor=0xffe6bc:x=18:y=11[v{i}]")
    filters.append("[v0][v1][v2][v3]xstack=inputs=4:layout=0_0|w0_0|0_h0|w0_h0:shortest=1")
    graph = ["-filter_complex", ";".join(filters)]
    if still:
        subprocess.run(["ffmpeg", "-v", "error", "-y", *inputs, *graph,
                        "-frames:v", "1", "-q:v", "2", str(OUT / f"{still}.jpg")], check=True)
    else:
        movie(inputs, graph, OUT / "moki-terrario.mp4")


if __name__ == "__main__":
    CLIPS.mkdir(exist_ok=True)
    with (OUT / "medidas.csv").open("w") as stream:
        writer = csv.writer(stream)
        writer.writerow("etapa,ropa,muestras,muestras_accion,poses,apoyos,muestras_captura,segundos_simulados_accion".split(","))
        for case in CASES:
            writer.writerow(render(*case))
    grid()
    grid("trepa")
    grid("captura")
