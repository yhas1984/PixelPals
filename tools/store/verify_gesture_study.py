"""Check the G01–03 studies and assemble a silent comparison from the unmodified Android frames."""
import argparse
import csv
from itertools import product
from pathlib import Path
import subprocess

from instrumentation_result import check_run
from verify_new_products import require

PETS = {"CORGI": 1300, "GINGER": 1600, "LUMI": 1500}
KEYS = list(product(PETS, ("BABY", "ADULT"), ("false", "true")))


def read(folder, stem):
    with (folder / f"{stem}.tsv").open(encoding="utf-8") as file:
        rows = list(csv.DictReader(file, delimiter="\t"))
    require([(r["pet"], r["age"], r["look"]) for r in rows] == KEYS, stem)
    return rows


def review(origin, folder):
    check_run(origin / "log.txt", "origins")
    origins = read(origin, "origins")
    raw = (folder / "log.txt").read_text(encoding="utf-8").splitlines()

    def entries(prefix):
        return [s[len(prefix):].strip() for s in raw if s.startswith(prefix)]

    methods = entries("INSTRUMENTATION_STATUS: test=")
    require(entries("INSTRUMENTATION_STATUS_CODE:") == ["1", "0"] * 2 and
            entries("INSTRUMENTATION_CODE:") == ["-1"] and raw.count("OK (2 tests)") == 1 and
            methods[::2] == methods[1::2] and
            sorted(methods[::2]) == ["bothSurfaces", "timingAndContacts"], methods)
    movement = read(folder, "contacts")
    cameras = read(folder, "surfaces")
    visits = read(folder, "visits")
    with (folder / "cues.tsv").open(encoding="utf-8") as file:
        cues = list(csv.DictReader(file, delimiter="\t"))
    require([(r["pet"], r["age"], r["look"], r["host"]) for r in cues] ==
            [key + (host,) for key in KEYS for host in ("HOME", "OVERLAY")], cues)
    for cue in cues:
        pet = cue["pet"]
        require(cue["free"] == {"CORGI": "INVITE", "GINGER": "BLINK", "LUMI": "GREET"}[pet] and
                2350 <= int(cue["freeMs"]) <= 2450 and int(cue["existingFollowUps"]) == int(pet == "CORGI"), cue)
    for visit in visits:
        require(visit["phase"] == ("PERCH" if visit["pet"] == "GINGER" else "ACTION") and
                0 < int(visit["ticks"]) < 950 and visit["returned"] == "true", visit)
        tag = "_".join(visit[k] for k in ("pet", "age", "look"))
        with (folder / f"object-{tag}.png").open("rb") as file:
            header = file.read(24)
        require(header[:8] == bytes.fromhex("89504e470d0a1a0a") and
                tuple(int.from_bytes(header[i:i+4], "big") for i in (16, 20)) == (1000, 760), tag)
    print("24 respuestas opcionales tras el gesto gratuito y 12 visitas al mobiliario")
    cursor = 0
    for src, track, screen in zip(origins, movement, cameras):
        pet = track["pet"]
        baby = track["age"] == "BABY"
        ms = PETS[pet]
        require(int(track["duration"]) == ms and float(track["rearSlip"]) < .6, track)
        require(0 < float(track["minArea"]) <= 1 <= float(track["maxArea"]) < 3, track)
        expected = (2, 0) if pet == "CORGI" else (0, 0) if pet == "LUMI" else (0, 2 if baby else 4)
        require((int(track["taps"]), int(track["presses"])) == expected, track)
        if pet == "CORGI":
            require(float(track["nearLift"]) > 12 and
                    (10 < float(track["reach"]) < 12 if baby else 20 < float(track["reach"]) < 22), track)
        elif pet == "GINGER":
            require(min(float(track["nearLift"]), float(track["farLift"])) > 12, track)
        elif pet == "LUMI":
            require(float(track["orbTravel"]) > 20 and screen["star"] == "off-then-on", track)
            require(.70 < float(src["orbU"]) < .8 and .4 < float(src["orbV"]) < .5, src)
        require((screen["still"], screen["drag"]) == ("reduced", "drag") and
                0 <= float(screen["silhouetteDiff"]) <= .05 and int(screen["edge"]) > 0 and
                min(int(screen["desktop"]), int(screen["home"])) >= 24 and
                int(screen["width"]) == 360 and src["width"] == screen["homeSide"], screen)
        require(int(screen["start"]) == cursor and int(screen["count"]) == ms // 20 + 1, screen)
        cursor += int(screen["count"])
    actual = sorted(f.name for f in (folder / "frames").glob("*.jpg"))
    require(actual == [f"{i:04d}.jpg" for i in range(cursor)], folder)
    print(f"{cursor} muestras dobles · 12 variantes · 3 gestos · 2 cámaras")
    print("Margen mínimo en escritorio", min(int(r["edge"]) for r in cameras))
    print("Área mínima relativa", min(float(r["minArea"]) for r in movement))
    print("Máxima diferencia de silueta", max(float(r["silhouetteDiff"]) for r in cameras))
    return cameras


def movie(folder, cameras, output):
    # The first and last image of each take show the neutral pose. Hold the last for 0.4s.
    total = sum(int(t["count"]) - 1 + 20 for t in cameras)
    with subprocess.Popen(["ffmpeg", "-v", "error", "-nostdin", "-f", "image2pipe", "-framerate", "50",
                           "-vcodec", "mjpeg", "-i", "pipe:0", "-an", "-c:v", "libx264", "-threads", "4",
                           "-preset", "medium", "-crf", "16", "-pix_fmt", "yuv420p", "-movflags", "+faststart",
                           "-y", str(output)], stdin=subprocess.PIPE) as process:
        with process.stdin as pipe:
            for take in cameras:
                for i in range(int(take["count"])):
                    frame = folder / "frames" / f"{int(take['start'])+i:04d}.jpg"
                    data = frame.read_bytes()
                    pipe.write(data if i < int(take["count"]) - 1 else data * 20)
        require(process.wait() == 0, "ffmpeg")
    audit = subprocess.check_output(["ffprobe", "-v", "error", "-show_entries",
                                     "stream=codec_type,width,height,r_frame_rate,nb_frames",
                                     "-of", "csv=p=0", str(output)], text=True).strip()
    require(audit == f"video,1104,606,50/1,{total}", audit)
    print(f"{total} fotogramas · {total/50:.1f} segundos · sin sonido")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--origins", type=Path, required=True)
    parser.add_argument("--evidence", type=Path, required=True)
    parser.add_argument("--video", type=Path)
    args = parser.parse_args()
    tracks = review(args.origins, args.evidence)
    if args.video:
        movie(args.evidence, tracks, args.video)
