#!/usr/bin/env python3
"""Read the local, redacted PixelPals video report without opening the store."""
import argparse
import datetime
import json
from pathlib import Path
import subprocess


def fetch(adb, package):
    component = f"{package}/com.pixelpals.app.debug.VideoDiagnosticsReceiver"
    result = subprocess.check_output(adb + [
        "shell", "am", "broadcast", "-a", "com.pixelpals.app.debug.VIDEO_REPORT", "-n", component
    ], text=True)
    if "Broadcast completed: result=-1" not in result:
        raise SystemExit("No se pudo generar el informe. Comprueba el paquete y la versión debug.")
    payload = subprocess.check_output(adb + ["exec-out", "run-as", package, "cat", "cache/video-report.json"])
    data = json.loads(payload)
    if data["schema"] != 1 or not data["testAds"] or any("receipt" in row for row in data["attempts"]):
        raise SystemExit("Formato de diagnóstico no válido.")
    return data


def summary(data):
    counts = data["counts"]
    print("PixelPals · Recompensas de prueba · Últimos 100 intentos como máximo")
    for title, key in [
        ("Intentos", "TAP"), ("Solicitudes", "REQUEST"), ("Cargas", "LOADED"),
        ("Reproducciones iniciadas", "SHOWN"), ("Impresiones", "IMPRESSION"),
        ("Premios reconocidos", "EARNED"), ("Premios entregados", "PAID"),
    ]:
        print(f"{title:<29}{counts[key]:>4}")
    for title, key in [
        ("Monedas abonadas", "coinsCredited"), ("Intentos con error", "attemptsWithErrors"),
        ("Pendientes", "pending"), ("Cancelaciones previas", "cancelledBeforeDisplay"),
        ("Cierres sin premio", "closedEarly"),
    ]:
        print(f"{title:<29}{data[key]:>4}")
    for row in data["attempts"]:
        time = datetime.datetime.fromtimestamp(row["startedUtcMs"] / 1000).astimezone()
        source = "Probador" if row["fitting"] else "Ganar"
        print(f'\n{time.isoformat(timespec="milliseconds")}  {row["version"]}  {source} · {row["kind"]} · {row["outcome"]}')
        for event in row["events"]:
            elapsed = f'+{event["ms"]} ms' if "ms" in event else "recuperado"
            code = f' · código {event["code"]}' if "code" in event else ""
            print(f'  {elapsed:>12}   {event["step"]}{code}')


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("-s", "--serial")
    parser.add_argument("-P", "--port", type=int)
    parser.add_argument("--qa", action="store_true", help="Usar la copia aislada backupqarewards")
    parser.add_argument("--json", type=Path, help="Guardar además el informe en este archivo")
    args = parser.parse_args()
    adb = ["adb"]
    if args.port:
        adb.extend(["-P", str(args.port)])
    if args.serial:
        adb.extend(["-s", args.serial])
    data = fetch(adb, "com.pixelpals.app.debug" + (".backupqarewards" if args.qa else ""))
    summary(data)
    if args.json:
        args.json.write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8")


if __name__ == "__main__":
    main()
