"""Aggregate completed window traces only. Keep the two passes for a variant together."""
import argparse
import csv
import json
import math
import statistics
import subprocess
from pathlib import Path

PETS = "CORGI GINGER LUMI MOKI TARO PATITO BLOOP ANGEL DIABLILLO YUKI MENTA TELA".split()
STYLES = ["BABY_BASE", "BABY_LOOK", "ADULT_BASE", "ADULT_LOOK"]
ROOT = Path("artifacts/muebles-pantalla")


def rows(path):
    with path.open() as reader:
        return list(csv.DictReader(reader))


def info(path):
    return {k:float(v) for k,v in (p.split("=") for p in (path / "done.txt").read_text().split())}


def p95(values):
    return round(sorted(values)[math.ceil(len(values) * .95) - 1], 2)


def actions(draws):
    return [d for d in draws if d["phase"] not in ("APPROACH", "RETURN", "IDLE", "BOARD", "DISMOUNT")]


def measure(folder):
    done = info(folder)
    draws = [d for d in rows(folder / "draws.csv") if d["phase"] != "IDLE"]
    assert actions(draws) and int(draws[-1]["ms"]) <= done["end"]
    gaps = [int(y["ms"]) - int(x["ms"]) for x,y in zip(draws,draws[1:])]
    assert min(gaps) >= 0
    # Some display modes repeat the callback for one intended VSYNC with a later deadline.
    unique = {}
    raw = 0
    for f in rows(folder / "frames.csv"):
        ns = int(f["ns"])
        if int(draws[0]["ms"]) <= ns/1e6 <= int(draws[-1]["ms"]):
            raw += 1
            if ns not in unique or int(f["deadline"]) < int(unique[ns]["deadline"]):
                unique[ns] = f
    frames = list(unique.values())
    assert len(frames) > 20
    copied = [int(d["ms"]) for d in rows(folder/"images.csv")] if (folder/"images.csv").exists() else []
    clean = [f for f in frames if not any(-20 <= int(f["ns"])/1e6 - ms <= 40 for ms in copied)]
    assert clean
    durations = [int(f["total"])/1e6 for f in frames]
    gpu = [int(f["gpu"])/1e6 for f in frames if int(f["gpu"]) > 0]
    deadlines = [int(f["total"]) > int(f["deadline"]) for f in frames if int(f["deadline"])>0]
    return dict(seconds=round(done["end"]/1e3,2), hz=round(done["hz"],1),
                draws=len(draws), draws_sec=round(len(gaps)*1e3/sum(gaps),2),
                gap_p95=p95(gaps), gap_max=max(gaps), gap_gt_34=sum(g>34 for g in gaps),
                gap_gt_50=sum(g>50 for g in gaps), frames=len(frames), duplicates=raw-len(frames),
                total_p50=round(statistics.median(durations),2), total_p95=p95(durations),
                total_max=round(max(durations),2), gpu_p95=p95(gpu) if gpu else None,
                outside_capture=len(clean), outside_p95=p95([int(f["total"])/1e6 for f in clean]),
                total_gt_16_67=sum(d>1000/60 for d in durations), deadline_count=len(deadlines),
                missed=sum(deadlines), dropped_reports=sum(int(f["missedCallbacks"]) for f in frames),
                answer_ms=int(done["answer"]-done["offer"]))


def movie(folder, out, images):
    output = out / (folder.name + ".mp4")
    if output.exists() and output.stat().st_mtime > max((folder/"done.txt").stat().st_mtime, Path(__file__).stat().st_mtime):
        return
    if folder.parents[1].name == "contact":
        # PixelCopy reads the last submitted buffer. Omit the walk skipped at the two edges.
        images = [d for d in images if d["phase"] not in ("IDLE","RETURN","APPROACH")][1:]
    listing = []
    for i, sample in enumerate(images):
        listing.append("file '%s.jpg'" % sample["n"])
        if i+1 < len(images):
            listing.append("duration %.3f" % ((int(images[i+1]["ms"])-int(sample["ms"]))/1000))
    manifest = folder / "movie.ffconcat"
    manifest.write_text("\n".join(listing) + "\n")
    subprocess.run(["ffmpeg","-v","error","-y","-f","concat","-safe","1","-i",str(manifest),
                    "-vf","fps=24","-pix_fmt","yuv420p","-c:v","libx264","-threads","3",
                    "-crf","17","-preset","veryfast","-movflags","+faststart","-an",str(output)],check=True)


def samples(folder, captures, done):
    active = actions(captures)
    start, stop = int(active[0]["ms"]), int(active[-1]["ms"])
    times = [start+(stop-start)*f for f in (.04,.21,.4,.59,.78,.95)]
    if done["answer"]:
        times = sorted([times[0],(start+done["offer"])/2,done["offer"]+150,done["answer"]+370,
                        done["answer"]+.53*(stop-done["answer"]), times[-1]])
    if folder.name.startswith("YUKI_"):
        times = [start+(stop-start)*f for f in (.046,.32,.455,.54,.69,.89)]
    return [folder / (min(active,key=lambda a:abs(int(a["ms"])-t))["n"]+".jpg") for t in times]


def gallery(root, results):
    template = Path(__file__).with_name("furniture_gallery.html").read_text()
    (root/"index.html").write_text(template.replace("/*DATA*/",json.dumps(results)))


def report(root, series, encode):
    results = []
    (root/"clips").mkdir(exist_ok=True,parents=True)
    (root/"sheets").mkdir(exist_ok=True)
    for pet in PETS:
        for extra in (["", "_WATER"] if pet=="TARO" else [""]):
            sheet = []
            for style in STYLES:
                name = pet+"_"+style+extra
                pair = None
                for run in series:
                    visual = root/run/"visual"/name
                    timing = visual if run == "contact" else root/run/"timing"/name
                    if all((d/"done.txt").exists() for d in (timing,visual)):
                        pair = timing,visual
                        break
                if pair is None:
                    continue
                timing, visual = pair
                captures = rows(visual/"images.csv")
                done = info(visual)
                assert len(captures) == done["captured"] and len(actions(captures)) >= 3
                assert all((visual/(str(i)+".jpg")).is_file() for i in range(len(captures)))
                full = root/"clean"/"timing"/name
                if (full/"done.txt").exists():
                    timing = full
                results.append(dict(name=name, series=visual.parents[1].name, timing=timing.parents[1].name, **measure(timing),
                                    pictures=len(captures), failed=done["failed"], hour=done["hour"],
                                    visual_answer_ms=int(done["answer"]-done["offer"])))
                sheet.extend(samples(visual,captures,done))
                if encode:
                    movie(visual,root/"clips",captures)
            if sheet:
                out = root/"sheets"/(pet+extra+".jpg")
                subprocess.run(["montage",*map(str,sheet),"-tile","6x","-geometry","224x170+1+1",
                                "-background","#18202c","-quality","90",str(out)],check=True)
    if results:
        if encode:
            gallery(root,results)
        with (root/"metrics.csv").open("w") as file:
            writer = csv.DictWriter(file,list(results[0]))
            writer.writeheader()
            writer.writerows(results)
        print(len(results),"pairs",sum(r["pictures"] for r in results),"pictures")
        for r in sorted(results, key=lambda x:x["gap_max"],reverse=True)[:5]:
            print(*(r[k] for k in ("name","draws_sec","gap_p95","gap_max","total_p95","missed")))


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root",type=Path,default=ROOT)
    parser.add_argument("--series",nargs="+",default=["garden","live","contact"],help="prefer the first complete pair")
    parser.add_argument("--encode",action="store_true")
    args = parser.parse_args()
    report(args.root,args.series,args.encode)
