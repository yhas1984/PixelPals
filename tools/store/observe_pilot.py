"""Offline review of aggregate counts from a voluntary pilot. No account IDs or network."""
import argparse
import csv
from datetime import date
from pathlib import Path


PRODUCTS = ("touch_bloom", "touch_ripple", "trail_honey", "trail_comet", "aura_lanterns", "aura_prism")
AVAILABILITY = "fecha toques estelas auras"
FAMILIES = {"toques": "touch_", "estelas": "trail_", "auras": "aura_"}
DAILY = "fecha tramo activos impresiones premios video_centimos packs_netos_centimos"
FUNNEL = ("producto vistos probados con_saldo compran_con_saldo compradores "
          "ventana_d1 regresan_d1 equipados_d1 ventana_d7 regresan_d7 equipados_d7")
COMPREHENSION = "precio alcance video personas"
JOURNEY = ("producto etapa superficie posicion saldo vistos probados completan ven_confirmacion "
           "cancelan compradores equipan retiran recuperan abren_ganar solicitan cargan impresiones "
           "premios regresan compran_al_volver")


def require(condition, message):
    if not condition:
        raise ValueError(message)


def read(path, schema, keys):
    fields = schema.split()
    with path.open(encoding="utf-8-sig", newline="") as stream:
        rows = csv.DictReader(stream)
        require(rows.fieldnames == fields, f"Cabecera inesperada en {path.name}")
        for line, row in enumerate(rows, 2):
            require(None not in row and all(row.values()), f"Fila incompleta en {path.name}, línea {line}")
            for name in fields[keys:]:
                require(row[name].isdigit() or (name == "packs_netos_centimos" and
                        row[name].startswith("-") and row[name][1:].isdigit()),
                        f"Revisar {name} en {path.name}, línea {line}")
                row[name] = int(row[name])
            yield row


def daily_report(days):
    days = sorted(days, key=lambda row: row["fecha"])
    result = []
    previous = None
    for row in days:
        day = date.fromisoformat(row["fecha"])
        require(day.isoformat() == row["fecha"] and day < date.today(), "Solo días completos en formato AAAA-MM-DD")
        require(previous is None or (day - previous).days == 1, "Días repetidos o sin registrar")
        previous = day
        require(row["tramo"] in ("base", "piloto"), "Solo se aceptan base y piloto")
    base = [d for d in days if d["tramo"] == "base"]
    pilot = [d for d in days if d["tramo"] == "piloto"]
    require(base + pilot == days, "La referencia debe preceder al piloto")
    for label, rows, minimum in (("Referencia", base, 7), ("Piloto", pilot, 14)):
        active = sum(row["activos"] for row in rows)
        sufficient = len(rows) >= minimum and active > 0
        result.append(f"{label} · {len(rows)} días · {active} días de actividad individual")
        if not sufficient:
            result.append(f"  Ventana incompleta. Se requieren {minimum} días completos y actividad en el período.")
        if active:
            ads, packs = [sum(r[k] for r in rows) * 10 / active for k in ("video_centimos", "packs_netos_centimos")]
            result.append(f"  EUR por 1.000 días de actividad · vídeos {ads:.2f} · packs {packs:.2f} · total {ads+packs:.2f}")
            result.append(f"  Impresiones {sum(r['impresiones'] for r in rows)} · premios {sum(r['premios'] for r in rows)}")
    return result


def availability_report(days, calendar, articles):
    """Report exposure windows separately. Paused sales never remove existing owners from D1/D7."""
    pilot = {r["fecha"]: r["activos"] for r in days if r["tramo"] == "piloto"}
    states = ("abierta", "mixta", "pausa")
    coverage = {}
    for entry in calendar:
        day = entry["fecha"]
        require(day in pilot and day not in coverage, "Fecha repetida o ajena al piloto en disponibilidad.csv")
        require(all(entry[f] in states for f in FAMILIES), f"Estado de venta desconocido el {day}")
        coverage[day] = entry
    if not coverage:
        return ["Disponibilidad de ventas · sin calendario de ofertas"]
    require(coverage.keys() == pilot.keys(), "Faltan días del piloto en disponibilidad.csv")
    lines = ["Disponibilidad de ventas · días completos y actividad individual por estado"]
    for family, prefix in FAMILIES.items():
        labels = []
        for state in states:
            matching = [day for day, entry in coverage.items() if entry[family] == state]
            labels.append(f"{state} {len(matching)} días ({sum(pilot[d] for d in matching)} de actividad)")
        lines.append(f"  {family} · " + " · ".join(labels))
        if all(r[family] == "pausa" for r in coverage.values()):
            require(not any(a["producto"].startswith(prefix) and a["vistos"] for a in articles),
                    f"Hay ofertas vistas de {family} durante una pausa total. Revisar fechas y versiones.")
    if any(entry[f] != "abierta" for entry in coverage.values() for f in FAMILIES):
        lines.append("  Oferta parcial. Evitar comparar ventas brutas. Mantener el seguimiento D1 y D7.")
    return lines


def comprehension_report(rows):
    """Count joint success, not the average of three independent percentages."""
    groups = {}
    for row in rows:
        outcome = tuple(row[key] for key in ("precio", "alcance", "video"))
        require(all(value in (0, 1) for value in outcome), "Las respuestas se anotan con 0 o 1")
        require(outcome not in groups, "Agrupar las respuestas iguales antes de importar")
        require(row["personas"] >= 0, "El número de personas no puede ser negativo")
        groups[outcome] = row["personas"]
    total = sum(groups.values())
    if not total:
        return ["Comprensión · sin observaciones"]
    correct = groups.get((1, 1, 1), 0)
    lines = [f"Comprensión sin ayuda · tres respuestas correctas {correct}/{total} ({correct / total:.1%})"]
    for i, label in enumerate(("Precio", "Alcance", "Vídeo")):
        count = sum(n for outcome, n in groups.items() if outcome[i])
        lines.append(f"  {label} · {count}/{total}")
    if total < 10:
        lines.append("  Muestra incompleta. Se requieren al menos 10 personas.")
    elif 5 * correct < 4 * total:
        lines.append("  Revisar la interfaz antes de ampliar. Menos del 80 % acertó las tres.")
    else:
        lines.append("  Se alcanzó el objetivo inicial de comprensión.")
    return lines


def funnel_report(rows):
    seen = set()
    result = []
    for row in rows:
        product = row["producto"]
        require(product in PRODUCTS and product not in seen, "Producto desconocido o repetido")
        seen.add(product)
        require(row["vistos"] >= row["probados"] >= row["con_saldo"] >= row["compran_con_saldo"],
                f"Revisar pruebas y saldo de {product}")
        require(row["compran_con_saldo"] <= row["compradores"] <=
                row["vistos"] - row["con_saldo"] + row["compran_con_saldo"],
                f"Revisar compradores de {product}")
        require(row["compradores"] >= row["ventana_d1"] >= row["ventana_d7"],
                f"Revisar ventanas de seguimiento de {product}")
        result.append(product)

        def metric(name, n, total, target):
            if not total:
                result.append(f"  {name} · sin denominador")
                return
            tag = " · revisar" if n / total < target else ""
            result.append(f"  {name} · {n}/{total} ({n / total:.1%}){tag}")

        metric("Prueba", row["probados"], row["vistos"], .15)
        metric("Compra tras prueba con saldo", row["compran_con_saldo"], row["con_saldo"], .10)
        for suffix in ("d1", "d7"):
            window, returns, worn = [row[f"{key}_{suffix}"] for key in ("ventana", "regresan", "equipados")]
            require(worn <= returns <= window, f"Revisar seguimiento {suffix} de {product}")
            metric(f"Equipado {suffix.upper()} entre quienes volvieron", worn, returns, .40 if suffix == "d7" else 0)
            result.append(f"  Sin volver {window-returns} · volvieron sin equiparlo {returns-worn} · pendientes {row['compradores']-window}")
    if seen != set(PRODUCTS):
        result.append("Sin observaciones de " + ", ".join(sorted(set(PRODUCTS) - seen)))
    return result


def journey_report(rows, articles):
    """First encounter per person and product, grouped by the observer before import."""
    groups = {}
    totals = {a["producto"]: a for a in articles}
    dimensions = JOURNEY.split()[:5]
    for row in rows:
        key = tuple(row[name] for name in dimensions)
        sku, age, surface, position, funds = key
        require(sku in PRODUCTS and sku in totals, "El recorrido requiere un producto de articulos.csv")
        require(age in ("bebe", "adulto") and surface in ("inicio", "escritorio", "sin_prueba")
                and position in ("inicial", "desplazamiento") and funds in ("suficiente", "1-6", "7+", "sin_prueba"),
                "Dimensiones de recorrido desconocidas")
        require(key not in groups, "Agrupar los recorridos idénticos antes de importar")
        require(row["vistos"] > 0 and all(row[name] >= 0 for name in JOURNEY.split()[5:]),
                f"Revisar el tamaño del grupo de {sku}")
        tested = surface != "sin_prueba"
        require(tested == (funds != "sin_prueba") and row["probados"] == (row["vistos"] if tested else 0),
                f"Separar los grupos sin prueba de {sku}")

        def chain(*fields):
            for previous, following in zip(fields, fields[1:]):
                require(row[previous] >= row[following], f"{sku} · {following} supera {previous}")

        chain("probados", "completan")
        chain("vistos", "ven_confirmacion", "compradores", "equipan", "retiran")
        chain("ven_confirmacion", "cancelan")
        chain("compradores", "recuperan")
        chain("vistos", "abren_ganar", "solicitan", "cargan", "impresiones", "premios", "regresan", "compran_al_volver")
        chain("compradores", "compran_al_volver")
        groups[key] = row
    if not groups:
        return ["Recorridos · sin observaciones por tramo de saldo"]

    def ratio(part, total):
        return f"{part}/{total} ({part / total:.1%})" if total else "sin denominador"

    result = ["Recorridos observados · personas únicas por artículo"]
    for sku, article in totals.items():
        subset = [r for key, r in groups.items() if key[0] == sku]
        if not subset:
            if article["vistos"]:
                result.append(f"{sku} · sin desglose")
            continue

        def count(measure, **filters):
            return sum(r[measure] for r in subset if all(r[k] == value for k, value in filters.items()))

        for name in ("vistos", "probados", "compradores"):
            require(count(name) == article[name], f"{sku} · {name} no coincide con articulos.csv")
        require(count("probados", saldo="suficiente") == article["con_saldo"]
                and count("compradores", saldo="suficiente") == article["compran_con_saldo"],
                f"{sku} · saldo suficiente no coincide con articulos.csv")
        result.append(sku)
        for position in ("inicial", "desplazamiento"):
            result.append(f"  Prueba · {position} · " + ratio(count("probados", posicion=position),
                                                            count("vistos", posicion=position)))
        for age in ("bebe", "adulto"):
            for surface in ("inicio", "escritorio"):
                group = dict(etapa=age, superficie=surface)
                if count("probados", **group):
                    result.append(f"  Prueba completa · {age} · {surface} · " +
                                  ratio(count("completan", **group), count("probados", **group)))
        for bracket, label in (("suficiente", "saldo suficiente"), ("1-6", "faltan 1–6"), ("7+", "faltan 7 o más")):
            result.append(f"  Compra tras prueba · {label} · " +
                          ratio(count("compradores", saldo=bracket), count("probados", saldo=bracket)))
        result.append(f"  Compra directa sin prueba previa · {count('compradores', saldo='sin_prueba')}")
        result.append(f"  Confirmación {count('ven_confirmacion')} · cancelan {count('cancelan')} · "
                      f"compran {count('compradores')} · equipan {count('equipan')} · "
                      f"retiran {count('retiran')} · recuperan {count('recuperan')}")
        result.append("  Ganar desde el artículo · " + " · ".join(
            f"{label} {count(field)}" for field, label in (
                ("abren_ganar", "aperturas"), ("solicitan", "solicitudes"), ("cargan", "cargas"),
                ("impresiones", "impresiones"), ("premios", "premios"),
                ("regresan", "regresos con premio"), ("compran_al_volver", "compras al volver"))))
    return result


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("folder", type=Path)
    args = parser.parse_args()
    try:
        assessment = args.folder / "comprension.csv"
        summary = comprehension_report(read(assessment, COMPREHENSION, 0) if assessment.exists() else [])
        days = list(read(args.folder / "dias.csv", DAILY, 2))
        summary += daily_report(days)
        articles = list(read(args.folder / "articulos.csv", FUNNEL, 1))
        window = args.folder / "disponibilidad.csv"
        summary += availability_report(days, read(window, AVAILABILITY, 4) if window.exists() else [], articles)
        summary += funnel_report(articles)
        journeys = args.folder / "recorridos.csv"
        summary += journey_report(read(journeys, JOURNEY, 5) if journeys.exists() else [], articles)
    except (OSError, ValueError) as error:
        parser.error(str(error))
    print(*summary, "Los umbrales orientan la revisión. La ampliación requiere valoración humana.", sep="\n")
