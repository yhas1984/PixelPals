"""Make a silent, real-time comparison from the local QA clips. Run after furniture_report.py --encode."""
import subprocess
from furniture_report import ROOT, STYLES, rows, info, actions

TITLES = [
    ("CORGI", "Corgi", "El hueso", "Explorador"),
    ("GINGER", "Ginger", "El trepador", "Coquette"),
    ("LUMI", "Lumi", "El árbol luminoso", "Guardián Astral"),
    ("MOKI", "Moki", "El terrario", "Ninja de Bambú"),
    ("TARO", "Taro", "El molinillo", "Jardinero"),
    ("TARO_WATER", "Taro", "El riego", "Jardinero"),
    ("PATITO", "Patito", "El estanque", "Marinero"),
    ("BLOOP", "Bloop", "El farol mágico", "Ilusionista"),
    ("ANGEL", "Ángel", "El arpa celestial", "Mensajero Celestial"),
    ("DIABLILLO", "Diablillo", "La caja de sorpresas", "Pirata"),
    ("YUKI", "Yuki", "El trineo", "Aviador"),
    ("MENTA", "Menta", "La piedra", "Princesa"),
    ("TELA", "Tela", "La telaraña", "Costurera"),
]


def caption(text,x,y,size,color="fff9eb"):
    return f"drawtext=fontfile=/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf:text='{text}':x={x}:y={y}:fontsize={size}:fontcolor=0x{color}"


def section(index, item, table, directory):
    key, pet, activity, look = item
    length = {"GINGER":9,"YUKI":7,"TARO_WATER":4,"TARO":4}.get(key,5)
    labels = [caption(f"{pet}   /   {activity}",16,16,30),
              caption(f"PixelPals    ·    {index:02} / 13", "w-tw-16",23,20,"ffce89")]
    filters = []
    args = ["ffmpeg","-v","error","-y"]
    for i, stage in enumerate(STYLES):
        name = key.split("_")[0]+"_"+stage+("_WATER" if key.endswith("_WATER") else "")
        run = table[name]["series"]
        visual = ROOT/run/"visual"/name
        samples = rows(visual/"images.csv")
        if run == "contact":
            samples = [s for s in samples if s["phase"] not in ("IDLE","APPROACH","RETURN")][1:]
        meta = info(visual)
        first = int(samples[0]["ms"])
        active = (int(actions(samples)[0]["ms"])-first)/1000
        start = (meta["answer"]-first)/1000 - 2.15 if meta["answer"] else active
        if key == "YUKI":
            start = active + .64
        if key == "GINGER":
            start = active + .55
        if key == "TELA":
            start += .82
        start = max(0,min(start,(int(samples[-1]["ms"])-first)/1000 - length - .08))
        args.extend(["-ss",f"{start:.3f}","-threads","2","-i",str(ROOT/"clips"/(name+".mp4"))])
        filters.append(f"[{i}:v]scale=616:468,setsar=1,tpad=stop_mode=clone:stop_duration=1,trim=duration={length},setpts=PTS-STARTPTS[v{i}]")
        title = ("Bebé" if i<2 else "Etapa adulta") + "   ·   " + (look if i%2 else "Original")
        labels.append(caption(title,16+632*(i%2),73+510*(i//2),19,"c9d6ff"))
    filters.append("[v0][v1][v2][v3]xstack=inputs=4:layout=0_0|632_0|0_510|632_510:fill=0x171c2a:shortest=1,pad=1280:1096:16:102:0x171c2a,"+",".join(labels))
    path = directory/f"{index:02}-{key}.mp4"
    subprocess.run(args + ["-filter_complex_threads","3","-filter_complex",";".join(filters),
                   "-an","-pix_fmt","yuv420p","-c:v","libx264","-preset","veryfast",
                   "-crf","17","-threads","4",str(path)],check=True)
    return path.name


if __name__ == "__main__":
    table = {r["name"]:r for r in rows(ROOT/"metrics.csv")}
    directory = ROOT/"sections"
    directory.mkdir(exist_ok=True)
    names = [section(i,t,table,directory) for i,t in enumerate(TITLES,1)]
    listing = directory/"sections.ffconcat"
    listing.write_text("".join(f"file '{name}'\n" for name in names))
    subprocess.run(["ffmpeg","-v","error","-y","-f","concat","-safe","1","-i",str(listing),
                    "-c","copy","-movflags","+faststart",str(ROOT/"mobiliario.mp4")],check=True)
