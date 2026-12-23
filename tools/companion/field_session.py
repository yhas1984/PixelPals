"""Host-side, read-only sampling for a 60-minute PixelPals debug session."""

import argparse
import csv
from datetime import datetime, timezone
from pathlib import Path
import re
from statistics import median
import subprocess
import time

PACKAGE = "com.pixelpals.app.debug"
SCENARIOS = ("inicio", "escritorio", "referencia")
PETS = ("corgi", "ginger", "lumi", "moki", "taro", "patito", "bloop", "angel", "diablillo", "yuki", "menta", "tela")
# Restrict process queries to the debug app. Never clear system counters.
QUERY = f"""
dumpsys battery
dumpsys power | grep 'mWakefulness='
echo brightness=$(settings get system screen_brightness)
case "$(dumpsys window | grep 'mCurrentFocus=')" in
    *"{PACKAGE}/com.pixelpals.app.MainActivity"*) echo main_focused=1 ;;
    *"mCurrentFocus=Window"*) echo main_focused=0 ;;
esac
ps -A -o NAME,PID,TIME | grep '^{PACKAGE.replace(".", "[.]")} '
dumpsys meminfo -s {PACKAGE} | grep 'TOTAL PSS:'
dumpsys gfxinfo {PACKAGE} | grep -E '^Stats since:|^Total frames rendered:|^Janky frames:'
exit 0
"""


def parse(data, scenario):
    def number(key, required=True):
        found = re.search(r"^\s*" + re.escape(key) + r"\s*(\d+)", data, re.M)
        if found:
            return int(found[1])
        if required:
            raise ValueError(f"Falta {key}")

    power = dict(re.findall(r"^\s*(\w+) powered: (true|false)", data, re.M))
    if (not {"USB", "AC", "Wireless"} <= power.keys() or "true" in power.values()
            or "UPDATES STOPPED" in data or number("status:") != 3):
        raise ValueError("Se necesita un móvil sin alimentación y en descarga real")
    if "mWakefulness=Awake" not in data:
        raise ValueError("Pantalla inactiva")
    # Keep only the focus bit. Never record the names of other apps.
    main_focused = number("main_focused=")
    if main_focused != int(scenario == "inicio"):
        raise ValueError("El foco de la actividad de PixelPals no coincide con el escenario")
    process = re.search(r"^" + re.escape(PACKAGE) + r"\s+(\d+)\s+(\d+):(\d+):(\d+)", data, re.M)
    if not process and scenario != "referencia":
        raise ValueError("PixelPals debug no está activo")
    charge = number("Charge counter:")
    if not 0 < charge < 2**31 - 1:
        raise ValueError("Contador de carga no disponible")
    return dict(main_focused=main_focused, charge_uah=charge, level=number("level:"), temp_c=number("temperature:") / 10,
                brightness=number("brightness="), pid=int(process[1]) if process else 0,
                cpu_s=(int(process[2])*3600 + int(process[3])*60 + int(process[4])) if process else 0,
                pss_kib=number("TOTAL PSS:") if process else 0,
                since=number("Stats since:", False), frames=number("Total frames rendered:", False),
                janky=number("Janky frames:", False))


def capture(args):
    if not re.fullmatch(r"[\w.-]+:\d+|adb-[\w.-]+\._adb-tls-connect\._tcp\.?", args.serial):
        raise ValueError("Usa el identificador de ADB inalámbrico ya autorizado")
    adb = [args.adb, "-s", args.serial, "shell"]
    started = time.monotonic()
    with args.file.open("x", encoding="utf-8", newline="") as out:
        for index in range(61):
            target = started + index * 60
            time.sleep(max(0, target - time.monotonic()))
            elapsed = time.monotonic() - started
            sample = parse(subprocess.check_output(adb + [QUERY], text=True, timeout=20), args.scenario)
            row = dict(utc=datetime.now(timezone.utc).isoformat(), seconds=round(elapsed, 2),
                       scenario=args.scenario, pet=args.pet, stage=args.etapa, **sample)
            if index == 0:
                writer = csv.DictWriter(out, fieldnames=row)
                writer.writeheader()
                pid = sample["pid"]
            if pid != sample["pid"] or elapsed - index * 60 > 5:
                raise ValueError("Proceso cambiado o muestreo interrumpido")
            writer.writerow(row)
            out.flush()
            print(index, row["scenario"], row["level"], row["temp_c"], flush=True)


def series(row):
    # Older recordings have no stage. Keep them separate from labelled samples.
    return row["scenario"], row["pet"], row.get("stage") or "sin-etapa"


def session(rows):
    first, last = rows[0], rows[-1]
    if (len(rows) != 61 or any(not 0 <= float(r["seconds"]) - i * 60 <= 5 for i, r in enumerate(rows))
            or len({(series(r), r["pid"]) for r in rows}) != 1):
        raise ValueError("Sesión incompleta o interrumpida")

    def delta(key):
        return int(last[key]) - int(first[key])

    def continuous(key):
        return all(r[key] not in ("", None) for r in rows) and all(
            int(b[key]) >= int(a[key]) for a, b in zip(rows, rows[1:]))

    if any(int(b["charge_uah"]) > int(a["charge_uah"]) for a, b in zip(rows, rows[1:])):
        raise ValueError("El contador de carga subió durante la descarga")
    if not continuous("cpu_s") or delta("charge_uah") >= 0:
        raise ValueError("Contadores reiniciados o descarga sin resolución suficiente")
    gfx = (first["since"] and all(r["since"] == first["since"] for r in rows)
           and continuous("frames") and continuous("janky") and delta("frames") > 0)
    return dict(mAh=-delta("charge_uah") / 1000, cpu_s=delta("cpu_s"),
                pss_MiB=median(int(r["pss_kib"]) for r in rows) / 1024,
                jank_pct=100 * delta("janky") / delta("frames") if gfx else None,
                brillo=median(int(r["brightness"]) for r in rows),
                temp_C=median(float(r["temp_c"]) for r in rows))


def report(paths):
    groups = {}
    times = []
    for path in paths:
        with path.open(encoding="utf-8", newline="") as src:
            rows = list(csv.DictReader(src))
        if not rows:
            raise ValueError(f"{path} sin datos")
        result = session(rows)
        start, end = (datetime.fromisoformat(r["utc"]) for r in (rows[0], rows[-1]))
        if end <= start or any(a < end and b > start for a, b in times):
            raise ValueError("Hay sesiones solapadas o duplicadas")
        times.append((start, end))
        key = series(rows[0])
        groups.setdefault(key, []).append(result)
        print(path.name, *key, result)
    for name, sessions in groups.items():
        print(*name, len(sessions), "sesiones")
        if len(sessions) < 3:
            print("Faltan sesiones para comparar")
            continue
        for key in sessions[0]:
            values = [s[key] for s in sessions if s[key] is not None]
            if len(values) == len(sessions):
                print(f"  {key} {median(values):.2f} [{min(values):.2f}, {max(values):.2f}]")
            else:
                print(f"  {key} sin datos comparables")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    modes = parser.add_subparsers(dest="mode", required=True)
    record = modes.add_parser("medir")
    record.add_argument("--adb", default="adb")
    record.add_argument("--serial", required=True)
    record.add_argument("--etapa", choices=("bebe", "adulto"), help="Etapa observada al iniciar la sesión")
    record.add_argument("scenario", choices=SCENARIOS)
    record.add_argument("pet", choices=PETS)
    record.add_argument("file", type=Path)
    modes.add_parser("resumen").add_argument("files", nargs="+", type=Path)
    args = parser.parse_args()
    try:
        if args.mode == "medir":
            capture(args)
        else:
            report(args.files)
    except (ValueError, OSError, subprocess.SubprocessError) as error:
        parser.error(str(error))


if __name__ == "__main__":
    main()
