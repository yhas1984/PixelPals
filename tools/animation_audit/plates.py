"""Lay out unmodified samples from each recording for quick side-by-side inspection."""
import sys
import subprocess
from measure import RAW, PETS, STAGES, SUITS, ROOT, GESTURES, read


def frame(folder, rows, fraction):
    row=rows[round((len(rows)-1)*fraction)]
    return str(folder/(row["n"]+".jpg"))


def plate(pet, prefix):
    path=ROOT/"sheets"
    path.mkdir(exist_ok=True)
    name=path/(prefix+pet+".jpg")
    if name.exists(): return
    cmd=["montage","-background","#242338","-font","DejaVu-Sans","-pointsize","13","-fill","white"]
    for stage in STAGES:
        for suit in SUITS:
            tag=prefix+"_".join([pet,stage,suit])
            home=RAW/(tag+"_home")
            desk=RAW/(tag+"_desktop")
            if not all((p/"done.txt").exists() for p in (home,desk)): return
            room=read(home)
            play=read(desk)
            active=[r for r in room if r["phase"]=="ACTION"]
            for i,t in enumerate([.03,.31,.59,.86]):
                chosen=active if pet!="GINGER" else [r for r in room if r["phase"]==["COIL","ASCEND_LOW","LAND_MID","PERCH"][i]]
                x=int(float(chosen[round((len(chosen)-1)*t)]["x"])*.64)
                y=int(float(chosen[round((len(chosen)-1)*t)]["y"])*.64)
                left=max(0,min(336,x-170))
                top=max(0,min(182,y-221))
                cmd += ["(",frame(home,chosen,t),"-crop",f"304x304+{left}+{top}","+repage",")"]
            for gesture,t in [("tap",.47),("hold",.89),("drag",.55),("shake",.11),("shake",.57),("release",.37),("landing",.73)]:
                subset=[r for r in play if r["gesture"]==gesture]
                cmd.append(frame(desk,subset,t))
    subprocess.run(cmd+["-tile","11x4","-geometry","152x152+1+1","-quality","93",str(name)],check=True)
    print(name)


def gesture_plate(pet, host):
    dest = ROOT / "sheets"
    dest.mkdir(exist_ok=True)
    name = dest / (pet + ("_home" if host == "home" else "") + ".jpg")
    if name.exists():
        return
    cmd = ["montage", "-background", "#26253a", "-font", "DejaVu-Sans"]
    picks = ([("stroke", .6), ("hold", .1), ("hold", .92), ("drag", .65), ("shake", .15),
              ("shake", .37), ("shake", .67), ("shake", .88), ("release", .16),
              ("release", .34), ("release", .82)] if host == "home" else
             [("tap", .5), ("hold", .84), ("drag", .6), ("carry", .79), ("shake", .1),
              ("shake", .29), ("shake", .5), ("shake", .71), ("shake", .9),
              ("release", .19), ("landing", .68)])
    for stage in STAGES:
        for suit in SUITS:
            folder = RAW / "_".join([pet, stage, suit, host])
            if not (folder / "done.txt").exists():
                return
            rows = read(folder)
            for label, fraction in picks:
                segment = [r for r in rows if r["gesture"] == label]
                src = frame(folder, segment, fraction)
                if host == "desktop":
                    cmd.append(src)
                else:
                    point = segment[round((len(segment) - 1) * fraction)]
                    left = max(0, min(400, int(float(point["x"]) * .64) - 120))
                    top = max(0, min(246, int(float(point["y"]) * .64) - 174))
                    cmd += ["(", src, "-crop", f"240x240+{left}+{top}", "+repage", ")"]
    subprocess.run(cmd + ["-tile","11x4","-geometry","142x142+1+1","-quality","95",str(name)],check=True)


if __name__=="__main__" and GESTURES:
    for pet in PETS:
        for host in ("home", "desktop"):
            gesture_plate(pet, host)
    sys.exit(0)


if __name__=="__main__":
    for pet in PETS:
        plate(pet, "" if "live" in sys.argv else "replay_")

def recovery_plates():
    source = RAW / "recovery"
    if not source.exists():
        return
    for stage in STAGES:
        for suit in SUITS:
            name = ROOT/"sheets"/f"recovery_{stage}_{suit}.jpg"
            inputs = [str(source / f"replay_{pet}_{stage}_{suit}_{mode}out_{step}.jpg")
                      for pet in PETS for mode in ("wave", "fling") for step in (0, 30, 60, 90, 120, 180, 300, 479)]
            subprocess.run(["montage","-background","#242338","-font","DejaVu-Sans",*inputs,
                            "-tile","16x12","-geometry","96x96+1+1","-quality","93",str(name)],check=True)


if __name__=="__main__" and "live" in sys.argv:
    recovery_plates()
