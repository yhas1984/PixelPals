"""Aggregate independent in-process recovery, loaded clip banks and optional live pacing."""
import csv
from statistics import median
import re
from measure import ROOT


def summarize_controls():
    source = ROOT / "raw/recovery"
    if not source.exists():
        return
    results=[]
    timing=[]
    for f in sorted(source.glob("replay_*.csv")):
        rows=list(csv.DictReader(f.open()))
        for hz in (20,60):
            for name in ("wave","fling"):
                wave = [r for r in rows if int(r["hz"])==hz and r["gesture"]==name]
                after = [r for r in rows if int(r["hz"])==hz and r["gesture"]==name+"out"]
                assert len(after)==hz*8
                stable=next((round(1000*(int(r["tick"])+1)/hz) for r in after if r["state"]=="IDLE"),None)
                poses=" ".join(dict.fromkeys(r["pose"] for r in wave))
                turns=[float(r["degrees"]) for r in wave]
                segment=[wave[-1] if name=="fling" else
                         [r for r in rows if int(r["hz"])==hz and r["gesture"]=="stop"][-1],*after]
                largest=max(abs(int(b["x"])-int(a["x"])) for a,b in zip(segment,segment[1:]))
                first=next((r for r in after if r["state"]=="IDLE"),None)
                results.append(dict(case=f.stem.removeprefix("replay_"),hz=hz,gesture=name,poses=poses,
                                    angle_range=round(max(turns)-min(turns),3),first_idle_ms=stable,final=after[-1]["state"],
                                    peak_dx_step=largest,release_x=segment[0]["x"],next_x=after[0]["x"],
                                    first_idle_y=first["y"] if first else None,final_y=after[-1]["y"]))
    with (ROOT/"recovery.csv").open("w") as stream:
        writer=csv.DictWriter(stream,fieldnames=results[0].keys())
        writer.writeheader()
        writer.writerows(results)
    with (ROOT/"inventory.tsv").open("w") as stream:
        for i,path in enumerate(sorted(source.glob("*_clips.tsv"))):
            stream.writelines(path.open().readlines()[bool(i):])
    with (ROOT/"touch.csv").open("w") as stream:
        stream.write("case,stroke_clicks,empty_taps,response\n")
        for path in sorted(source.glob("*_touch.txt")):
            stream.write(path.read_text().removeprefix("replay_")+"\n")
    print("Controlled cases",len(results),"missing idle",sum(r["first_idle_ms"] is None for r in results))
    for pet in sorted(set(r["case"].split("_")[0] for r in results)):
        crew=[r for r in results if r["case"].startswith(pet+"_")]
        times=[r["first_idle_ms"] for r in crew if r["first_idle_ms"] is not None]
        print(pet,len(crew),"idle",len(times),min(times or [0]),max(times or [0]),"wave rotation",
              sorted(set(r["angle_range"] for r in crew if r["gesture"]=="wave")))


def summarize_timing():
    results=[]
    for f in sorted((ROOT/"raw/timing").glob("*/draws.csv")):
        series=list(csv.DictReader(f.open()))
        info=(f.parent/"done.txt").read_text()
        for phase in ("0","1"):
            ticks=[int(row["elapsed_us"])/1000 for row in series if row["phase"]==phase]
            if len(ticks)<2: continue
            diffs=sorted(b-a for a,b in zip(ticks,ticks[1:]))
            results.append(dict(case=f.parent.name,phase="after" if phase=="1" else "move",
                                draws=len(ticks),span_ms=round(ticks[-1]-ticks[0],1),
                                median_ms=round(median(diffs),1),p95_ms=round(diffs[int(.95*(len(diffs)-1))],1),
                                longest_ms=round(max(diffs),1),over_50ms=sum(d>50 for d in diffs),
                                first_idle_ms=int(re.search(r"idle_ms=(-?\d+)",info)[1]),
                                final=info.split("final=")[1].strip()))
    if not results: return
    with (ROOT/"pacing.csv").open("w") as stream:
        writer=csv.DictWriter(stream,fieldnames=results[0].keys())
        writer.writeheader()
        writer.writerows(results)
    for host in ("home","desktop"):
        group=[r for r in results if r["case"].endswith(host) and r["phase"]=="move"]
        if not group: continue
        print(host,len(group),"median",median(r["median_ms"] for r in group),
              "p95 median",median(r["p95_ms"] for r in group),"max",max(r["longest_ms"] for r in group),
              "over50",sum(r["over_50ms"] for r in group),"intervals",sum(r["draws"]-1 for r in group))
        if host=="desktop":
            print("No IDLE", [r["case"] for r in group if r["first_idle_ms"]<0])


if __name__=="__main__":
    summarize_controls()
    summarize_timing()
