"""Verify that the evidence belongs to live QA windows. Report coverage without judging aesthetics."""
import csv
import json
import subprocess
from collections import Counter
from measure import ROOT, RAW, PETS, STAGES, SUITS, HOSTS, GESTURES, read


def desktop_gestures():
    cases = json.loads((ROOT / "cases.json").read_text())
    checks = []
    for data in cases:
        key = data["case"]
        if key.startswith("replay_") or data["host"] != "desktop":
            continue
        folder = RAW / key
        frames = read(folder)
        drag = [r for r in frames if r["gesture"] == "shake"]
        issues = []
        if len(frames) != data["frames"] or int((folder / "draws.txt").read_text()) <= 0:
            issues.append("capture")
        if not {"tap", "hold", "drag", "carry", "shake", "release", "fling", "landing"} <= data["markers"].keys():
            issues.append("coverage")
        if "cloud=true" not in data["result"] or any(
                r["cloud"] == "true" and r["gesture"] not in ("tap", "idle") for r in frames):
            issues.append("cloud")
        if any(r["state"] != "DRAGGING" for r in drag):
            issues.append("lost grip")
        def reversals(column):
            xs = [float(r[column]) for r in drag]
            signs = [b > a for a, b in zip(xs, xs[1:]) if abs(b-a) > 10]
            return sum(a != b for a, b in zip(signs, signs[1:]))
        # A 10.1 px move can be a 10 px window move. Keep both raw counts,
        # then compare each position against the same grab point to catch a real miss.
        gaps = [float(r["dx"]) - int(r["x"]) for r in drag]
        spread = max(gaps) - min(gaps)
        if min(reversals("dx"), reversals("x")) < 3 or spread > 2:
            issues.append("reversals")
        if data["gestures"]["shake"]["unique_images"] <= 1:
            issues.append("unchanged")
        def peak(phase):
            return max(abs(int(a["x"])-int(b["x"])) for a,b in zip(frames,frames[1:]) if b["gesture"] == phase)
        checks.append(dict(case=key, frames=len(frames), finger_turns=reversals("dx"),
                           window_turns=reversals("x"), grip_spread_px=round(spread,3), poses=" ".join(data["focus_poses"]),
                           angle_range=data["gestures"]["shake"]["rotation_range"],
                           release_peak_dx=peak("release"), landing_peak_dx=peak("landing"),
                           last_state=frames[-1]["state"], result=", ".join(issues) or "OK"))
    if not checks:
        return
    with (ROOT / "desktop.csv").open("w") as stream:
        writer = csv.DictWriter(stream, fieldnames=checks[0].keys())
        writer.writeheader()
        writer.writerows(checks)
    print(len(checks), "desktop recordings", Counter(r["result"] for r in checks))


def coverage():
    cases = {d["case"]: d for d in json.loads((ROOT/"cases.json").read_text()) if not d["case"].startswith("replay_")}
    records = []
    routes = []
    displacements = []
    for pet in PETS:
        for age in STAGES:
            for suit in SUITS:
                key = "_".join((pet,age,suit))
                if not all(key+"_"+host in cases for host in HOSTS):
                    continue
                case = {h:cases[key+"_"+h] for h in HOSTS}
                guard = []
                frames = {}
                for host, info in case.items():
                    label = key+"_"+host
                    folder = RAW/label
                    rows = read(folder)
                    frames[host] = rows
                    if int((folder/"draws.txt").read_text()) == 0: guard.append(host+" draw")
                    if len(rows) != info["frames"]: guard.append(host+" count")
                    fmt = subprocess.check_output(["ffprobe","-v","error","-select_streams","v:0","-show_entries","stream=duration","-of","csv=p=0",str(ROOT/"clips"/(label+".mp4"))])
                    if abs(float(fmt)-info["duration"]) > .13: guard.append(host+" time")
                    if not all(int(b["ms"])>int(a["ms"]) for a,b in zip(rows,rows[1:])): guard.append(host+" order")
                    required = {"hold","drag","shake","release"}
                    required |= {"idle","stroke","visit","returned"} if host=="home" else {"tap","carry","fling","landing"}
                    if not required.issubset(info["markers"]): guard.append(host+" markers")
                h, d = case["home"],case["desktop"]
                phases = {r["phase"] for r in frames["home"] if r["gesture"]=="visit"}
                wanted = {"APPROACH","RETURN"}
                wanted |= {"COIL","LAND_LOW","LAND_MID","LAND_TOP","PERCH","DESCEND","LAND_FLOOR"} if pet=="GINGER" else {"BOARD","ACTION","DISMOUNT"}
                if not wanted <= phases: guard.append("phases "+str(wanted-phases))
                if "mueble=true" not in h["result"]: guard.append("direct furniture tap")
                if "care=true" not in h["result"] or not (RAW/h["case"]/"care.jpg").is_file(): guard.append("care")
                if "cloud=true" not in d["result"]: guard.append("cloud")
                if any(r["cloud"]=="true" and r["gesture"] not in ("tap","idle") for r in frames["desktop"]): guard.append("retained cloud")
                shake = [r for r in frames["desktop"] if r["gesture"]=="shake"]
                if any(r["state"]!="DRAGGING" for r in shake): guard.append("drag")
                if len(shake)<7: guard.append("undersampled")
                def switches(name):
                    xs = [float(r[name]) for r in shake]
                    signs=[b>a for a,b in zip(xs,xs[1:]) if abs(b-a)>10]
                    return sum(x!=y for x,y in zip(signs,signs[1:]))
                if switches("dx")<3: guard.append("finger reversals")
                def group(rows, gesture):
                    return [r for r in rows if r["gesture"]==gesture]
                def gap(rows):
                    return max(int(y["ms"])-int(x["ms"]) for x,y in zip(rows,rows[1:]))
                contact_ms = sum(int(b["ms"])-int(a["ms"]) for a,b in zip(frames["home"],frames["home"][1:])
                                  if a["phase"] in ("ACTION","LAND_MID","PERCH"))
                launch = group(frames["desktop"],"landing")
                opening = group(frames["desktop"],"idle")
                shake_info=d["gestures"]["shake"]
                def stamp(row):
                    return f'{int(row["ms"])/1000:.2f}'
                visit = [r for r in frames["home"] if r["phase"] in ("ACTION", "LAND_MID", "PERCH")]
                marks = {"case": key}
                for label in ("visit", "action", "returned"):
                    marks[label + "_s"] = round(h["markers"][label], 3)
                marks["action_last_s"] = stamp(visit[-1])
                marks["action_changes_s"] = " ".join(
                    stamp(r)+"="+r["pose"] for i,r in enumerate(visit)
                    if not i or r["pose"] != visit[i-1]["pose"] or r["phase"] != visit[i-1]["phase"])
                for label in ("tap", "hold", "drag", "shake", "release", "fling", "landing"):
                    marks[label + "_s"] = round(d["markers"][label], 3)
                marks["shake_last_s"] = stamp(shake[-1])
                marks["shake_changes_s"] = " ".join(stamp(r)+"="+r["pose"] for i,r in enumerate(shake)
                                                    if not i or r["pose"] != shake[i-1]["pose"])
                routes.append(marks)
                for period in ("idle", "release", "landing"):
                    a,b=max(((a,b) for a,b in zip(frames["desktop"], frames["desktop"][1:])
                             if b["gesture"]==period),
                            key=lambda pair: abs(int(pair[0]["x"])-int(pair[1]["x"])))
                    displacements.append(dict(case=key,period=period,from_ms=a["ms"],to_ms=b["ms"],
                        interval_ms=int(b["ms"])-int(a["ms"]),from_x=a["x"],to_x=b["x"],
                        dx=int(b["x"])-int(a["x"]),from_y=a["y"],to_y=b["y"],
                        from_pose=a["pose"],to_pose=b["pose"],from_state=a["state"],to_state=b["state"]))
                records.append(dict(case=key,home=h["frames"],desktop=d["frames"],
                    phases=len(phases-{"-"}),home_animation=" ".join(h["focus_poses"]),home_focus_ms=contact_ms,
                    stroke=" ".join(h["cues"]),home_shake_dx=h["gestures"]["shake"]["dx"],opening_dy=max(int(r["y"]) for r in opening)-min(int(r["y"]) for r in opening),
                    reversals=switches("dx"),window_reversals=switches("x"),shake_x=shake_info["dx"],
                    shake_poses=" ".join(d["focus_poses"]),rotation_range=shake_info["rotation_range"],
                    distinct=shake_info["unique_images"],samples=len(shake),changed_pct=shake_info["change_pct"],
                    after_fling=launch[-1]["state"],max_gap_h=gap(frames["home"]),max_gap_d=gap(frames["desktop"]),
                    review=" | ".join(guard) or "OK"))
    if not records: return
    with (ROOT/"lateral.csv").open("w") as stream:
        writer=csv.DictWriter(stream,fieldnames=displacements[0].keys())
        writer.writeheader()
        writer.writerows(displacements)
    with (ROOT/"marks.csv").open("w") as stream:
        writer=csv.DictWriter(stream,fieldnames=routes[0].keys())
        writer.writeheader()
        writer.writerows(routes)
    with (ROOT/"live.csv").open("w") as stream:
        writer=csv.DictWriter(stream,fieldnames=records[0].keys())
        writer.writeheader()
        writer.writerows(records)
    print(len(records),"pairs",sum(r["home"]+r["desktop"] for r in records),"samples",Counter(r["review"] for r in records))
    for pet in PETS:
        rows=[r for r in records if r["case"].startswith(pet+"_")]
        if not rows: continue
        print(pet,len(rows),"frames",{r["shake_poses"] for r in rows},"x", [r["shake_x"] for r in rows],
              "deg", [r["rotation_range"] for r in rows], "diff",[r["changed_pct"] for r in rows], "states",Counter(r["after_fling"] for r in rows))
    for r in records:
        if r["review"]!="OK": print(r["case"],r["review"])


if __name__=="__main__":
    coverage()
    if GESTURES:
        desktop_gestures()
