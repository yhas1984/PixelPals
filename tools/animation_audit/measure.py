"""Turn app-only view recordings into time-aligned clips and objective motion measurements."""
import csv
import hashlib
import json
import os
import subprocess
import sys
import time
from pathlib import Path
from statistics import median

import numpy as np
from PIL import Image

GESTURES = os.getenv("PIXELPALS_AUDIT") == "gestures"
ROOT = Path(__file__).resolve().parents[2] / "artifacts" / ("gestos-fase1" if GESTURES else "animaciones-fase0")
RAW = ROOT / "raw"
PETS = "CORGI GINGER LUMI MOKI TARO PATITO BLOOP ANGEL DIABLILLO YUKI MENTA TELA".split()
STAGES = ["BABY", "ADULT"]
SUITS = ["BASE", "LOOK"]
HOSTS = ["home", "desktop"]


def read(folder):
    with (folder / "frames.csv").open() as stream:
        return list(csv.DictReader(stream))


def files(frame_list, folder):
    return [folder / (str(row["n"])+".jpg") for row in frame_list]


def unique(rows, key):
    return list(dict.fromkeys(r[key] for r in rows if r[key] != "-"))


def measure(folder, rows):
    replay = folder.name.startswith("replay_")
    pet, age, suit, host = folder.name.removeprefix("replay_").split("_")
    start = {k: int(next(r["ms"] for r in rows if r["gesture"] == k))/1000 for k in unique(rows,"gesture")}
    focus = [r for r in rows if r["phase"] in ("ACTION", "LAND_MID", "PERCH")] if host=="home" else [r for r in rows if r["gesture"]=="shake"]
    assert focus, folder
    if host=="home":
        start["action"]=int(focus[0]["ms"])/1000
    delta = [int(y["ms"])-int(x["ms"]) for x,y in zip(rows,rows[1:])]
    answer = dict(case=folder.name,pet=pet,age=age,suit=suit,host=host,frames=len(rows),
                  duration=round((int(rows[-1]["ms"])+median(delta))/1000,3),
                  gap=max(delta),focus_samples=len(focus),focus_poses=unique(focus,"pose"),
                  cues=unique(rows,"cue"),result=(folder/"done.txt").read_text().split(" ",1)[1],markers=start)
    answer["gestures"] = {}
    for gesture in start:
        sample = focus if gesture == "action" else [r for r in rows if r["gesture"]==gesture]
        states = unique(sample,"state")
        x = [int(r["x"]) for r in sample]
        rotation = [float(r["rotation"]) for r in sample]
        m = dict(states=states,poses=unique(sample,"pose"),dx=max(x)-min(x),
                 rotation_range=round(max(rotation)-min(rotation),3))
        if host=="desktop":
            images = files(sample,folder)
            m["unique_images"] = len({hashlib.sha256(img.read_bytes()).digest() for img in images})
            if gesture in ["shake","drag","tap","hold","release","landing","carry"]:
                # Use decoded RGB differences as a magnitude indicator. Secondary effects also count.
                pixels = np.array([np.asarray(Image.open(img).convert("RGB").resize((96,96))) for img in images],dtype=np.int16)
                visible = np.abs(pixels-[38,37,58]).max(axis=3) > 25
                assert visible.sum(axis=(1,2)).max()>60, folder
                mask = visible.any(axis=0)
                spread = np.ptp(pixels,axis=0).max(axis=2)
                m["change_pct"] = round(100*((spread>22)&mask).sum()/mask.sum(),1)
        answer["gestures"][gesture] = m
    return answer


def encode(folder, rows, out):
    # Fixed-step replay is 20 Hz. For wall-clock recordings use measured frame times.
    target=out/(folder.name+".mp4")
    if target.exists():
        return
    if folder.name.startswith("replay_"):
        source = ["-framerate","20","-start_number","0","-i",str(folder/"%d.jpg")]
    else:
        playlist=out/(folder.name+".ffconcat")
        with playlist.open("w") as f:
            for i, row in enumerate(rows):
                dt=(int(rows[i+1]["ms"])-int(row["ms"]))/1000 if i+1<len(rows) else .055
                f.write("file '"+str(folder/(row["n"]+".jpg"))+"'\nduration "+str(dt)+"\n")
        source=["-f","concat","-safe","0","-i",str(playlist),"-vf","fps=30"]
    tmp=target.with_suffix(".tmp.mp4")
    subprocess.run(["ffmpeg","-v","error","-y","-threads","2",*source,"-frames:v",str(len(rows) if folder.name.startswith("replay_") else 99999),"-an","-c:v","libx264","-threads","3","-pix_fmt","yuv420p","-preset","veryfast","-crf","17","-movflags","+faststart",str(tmp)],check=True)
    tmp.replace(target)


def process():
    dest = ROOT / "clips"
    dest.mkdir(exist_ok=True)
    all_cases=[]
    for source in ["replay_",""]:
        for pet in PETS:
            for age in STAGES:
                for suit in SUITS:
                    for host in HOSTS:
                        case = source + "_".join([pet,age,suit,host])
                        folder = RAW/case
                        if not (folder/"done.txt").exists():
                            continue
                        report = dest/(case+".json")
                        if not report.exists():
                            rows=read(folder)
                            assert len(rows)==len(files(rows,folder)) and all(i.is_file() for i in files(rows,folder))
                            result=measure(folder,rows)
                            encode(folder,rows,dest)
                            report.write_text(json.dumps(result,ensure_ascii=False,indent=2))
                            print(case, result["focus_poses"],flush=True)
                        all_cases.append(json.loads(report.read_text()))
    (ROOT/"cases.json").write_text(json.dumps(all_cases,ensure_ascii=False))
    with (ROOT/"matrix.csv").open("w") as dest:
        writer=csv.writer(dest)
        writer.writerow("case frames duration_s focus_samples focus_poses focus_states tap_poses hold_poses drag_poses shake_poses shake_dx shake_rotation_range shake_distinct_images shake_change_pct release_poses landing_poses result".split())
        for data in all_cases:
            m=data["gestures"]
            shake=m["shake"]
            def poses(key): return " ".join(m.get(key,{}).get("poses",[]))
            writer.writerow([data["case"],data["frames"],data["duration"],data["focus_samples"]," ".join(data["focus_poses"]),
                            " ".join(m.get("action",shake)["states"]),poses("tap"),poses("hold"),poses("drag"),poses("shake"),
                            shake["dx"],shake["rotation_range"],shake.get("unique_images"),shake.get("change_pct"),
                            poses("release"),poses("landing"),data["result"]])
    return len(all_cases)


if __name__=="__main__":
    while process() < int(sys.argv[1] if len(sys.argv)>1 else 0):
        time.sleep(7)
