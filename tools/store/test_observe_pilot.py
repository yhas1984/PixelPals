import unittest
from datetime import date, timedelta
from pathlib import Path
from tempfile import TemporaryDirectory

from observe_pilot import (AVAILABILITY, availability_report, COMPREHENSION, DAILY, FUNNEL, JOURNEY, comprehension_report, daily_report,
                           funnel_report, journey_report, read)


class ObservationTest(unittest.TestCase):
    def setUp(self):
        counts = ["touch_bloom", 120, 27, 21, 8, 10, 9, 7, 5, 6, 4, 2]
        self.item = dict(zip(FUNNEL.split(), counts))
        self.days = [dict(zip(DAILY.split(), [
            (date.today() - timedelta(days=21 - i)).isoformat(),
            "base" if i < 7 else "piloto", 100, 8, 6, 50, 100,
        ])) for i in range(21)]

    def test_published_templates_match_the_importer(self):
        folder = Path(__file__).resolve().parents[2] / "docs/monetizacion/personalizacion/nuevos-productos/observacion"
        for name, schema, keys in [("articulos", FUNNEL, 1), ("dias", DAILY, 2),
                                   ("comprension", COMPREHENSION, 0), ("recorridos", JOURNEY, 5),
                                   ("disponibilidad", AVAILABILITY, 4)]:
            with self.subTest(template=name):
                self.assertEqual([], list(read(folder / f"{name}.csv", schema, keys)))

    def test_partial_sales_do_not_shorten_retention_or_change_the_income_window(self):
        before = daily_report(self.days) + funnel_report([self.item])
        calendar = [dict(fecha=d["fecha"], toques="abierta", estelas="mixta", auras="pausa")
                    for d in self.days[7:]]
        calendar[-1]["toques"] = "pausa"
        result = " ".join(availability_report(self.days, reversed(calendar), [self.item]))
        self.assertIn("toques · abierta 13 días (1300 de actividad)", result)
        self.assertIn("mixta 14 días (1400 de actividad)", result)
        self.assertIn("pausa 14 días (1400 de actividad)", result)
        self.assertIn("Oferta parcial", result)
        self.assertEqual(before, daily_report(self.days) + funnel_report([self.item]))

    def test_empty_incomplete_and_inconsistent_sale_calendars(self):
        self.assertIn("sin calendario", availability_report(self.days, [], [self.item])[0])
        calendar = [dict(fecha=d["fecha"], toques="pausa", estelas="abierta", auras="abierta")
                    for d in self.days[7:]]
        for invalid in [calendar[:-1], calendar + calendar[:1], calendar + [dict(calendar[0], fecha=self.days[2]["fecha"])],
                        [dict(calendar[0], auras="error"), *calendar[1:]]]:
            with self.assertRaises(ValueError):
                availability_report(self.days, invalid, [])
        with self.assertRaisesRegex(ValueError, "pausa total"):
            availability_report(self.days, calendar, [self.item])

    def journeys(self):
        def row(n, sales, gap, **data):
            base = dict.fromkeys(JOURNEY.split(), 0)
            return dict(base, producto="touch_bloom", etapa="bebe", superficie="inicio" if gap != "sin_prueba" else gap,
                        posicion="inicial", saldo=gap, vistos=n, probados=n if gap != "sin_prueba" else 0,
                        compradores=sales, ven_confirmacion=sales) | data

        return [row(21, 8, "suficiente", completan=19, equipan=6, retiran=1),
                row(4, 1, "1-6", superficie="escritorio", abren_ganar=4, solicitan=3, cargan=3, impresiones=2,
                    premios=2, regresan=1, compran_al_volver=1),
                row(2, 0, "7+", etapa="adulto", posicion="desplazamiento"),
                row(93, 1, "sin_prueba", posicion="desplazamiento")]

    def test_trials_distinguish_direct_sales_and_one_video_shortfall(self):
        text = "\n".join(journey_report(self.journeys(), [self.item]))
        for result in ("8/21", "1/4 (25.0%)", "0/2", "directa sin prueba previa · 1", "19/21",
                       "solicitudes 3", "impresiones 2", "premios 2", "compras al volver 1"):
            self.assertIn(result, text)

    def test_reject_incomplete_funnel_or_unsupported_segments(self):
        rows = self.journeys()
        for change in (dict(cargan=4), dict(compran_al_volver=2), dict(retiran=1), dict(saldo="56"),
                       dict(superficie="sin_prueba"), dict(posicion="alias"), dict(completan=5)):
            with self.assertRaises(ValueError):
                journey_report([dict(rows[1], **change), *rows[:1], *rows[2:]], [self.item])
        for bad in (rows[:-1], [*rows, rows[1]]):
            with self.assertRaises(ValueError):
                journey_report(bad, [self.item])
        with self.assertRaises(ValueError):
            journey_report(rows, [dict(self.item, compran_con_saldo=9)])
        self.assertIn("sin observaciones", journey_report([], [self.item])[0])

    def test_today_and_future_dates_cannot_complete_a_window(self):
        for offset in (0, 1):
            with self.assertRaises(ValueError):
                daily_report([dict(self.days[0], fecha=(date.today() + timedelta(days=offset)).isoformat())])

    def test_cannot_count_more_direct_sales_than_untried_visitors(self):
        with self.assertRaises(ValueError):
            funnel_report([dict(self.item, vistos=27, con_saldo=27, compran_con_saldo=9)])

    def test_return_and_incomplete_windows_are_distinct(self):
        report = "\n".join(funnel_report([self.item]))
        self.assertIn("2/4 (50.0%)", report)
        self.assertIn("Sin volver 2 · volvieron sin equiparlo 2 · pendientes 4", report)
        self.assertIn("8/21", report)

    def test_missing_followup_does_not_count_as_rejection(self):
        item = dict(self.item, ventana_d7=0, regresan_d7=0, equipados_d7=0)
        self.assertIn("D7 entre quienes volvieron · sin denominador", "\n".join(funnel_report([item])))

    def test_duplicated_or_impossible_data_rejected(self):
        for records in ([self.item] * 2, [dict(self.item, regresan_d7=8)],
                        [dict(self.item, vistos=4)], [dict(self.item, producto="unlisted")]):
            with self.assertRaises(ValueError):
                funnel_report(records)

    def test_revenue_and_full_weeks(self):
        report = "\n".join(daily_report(self.days))
        self.assertIn("vídeos 5.00 · packs 10.00 · total 15.00", report)
        self.assertNotIn("incompleta", report)
        self.assertIn("incompleta", "\n".join(daily_report(self.days[:-1])))
        with self.assertRaises(ValueError):
            daily_report(self.days[:4] + self.days[6:])
        with self.assertRaises(ValueError):
            daily_report(self.days + self.days[:1])

    def test_headers_are_an_allowlist(self):
        with TemporaryDirectory() as folder:
            path = Path(folder) / "dias.csv"
            path.write_text(",".join(DAILY.split()) + ",account\n")
            with self.assertRaises(ValueError):
                list(read(path, DAILY, 2))

    def test_comprehension_requires_three_answers_from_the_same_people(self):
        complete = dict(precio=1, alcance=1, video=1, personas=7)
        missed_one = [dict(complete, personas=1, **{key: 0}) for key in ("precio", "alcance", "video")]
        report = "\n".join(comprehension_report([complete, *missed_one]))
        self.assertIn("7/10", report)
        self.assertEqual(report.count("9/10"), 3)
        self.assertIn("Revisar", report)
        exactly = [dict(complete, personas=8), *missed_one[:2]]
        self.assertIn("Se alcanzó", "\n".join(comprehension_report(exactly)))

    def test_empty_small_duplicate_and_invalid_comprehension_groups(self):
        row = dict(precio=1, alcance=1, video=1, personas=9)
        self.assertIn("sin observaciones", comprehension_report([])[0])
        self.assertIn("incompleta", comprehension_report([row])[-1])
        for rows in ([row, row], [dict(row, video=2)], [dict(row, personas=-1)]):
            with self.assertRaises(ValueError):
                comprehension_report(rows)


if __name__ == "__main__":
    unittest.main()
