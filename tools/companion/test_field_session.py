import unittest

from field_session import PETS, parse, series, session


BATTERY = """  AC powered: false
  USB powered: false
  Wireless powered: false
  Dock powered: false
  Charge counter: 3358000
  status: 3
  level: 81
  temperature: 289
  mWakefulness=Awake
brightness=4
main_focused=0
"""
APP = """com.pixelpals.app.debug     12362 00:03:23
           TOTAL PSS:   177127            TOTAL RSS:   312624       TOTAL SWAP PSS:    65892
Stats since: 1038222815179728ns
Total frames rendered: 46756
Janky frames: 209 (0.45%)
"""


class SessionTest(unittest.TestCase):
    def test_reads_process_and_reference(self):
        sample = parse(BATTERY.replace("main_focused=0", "main_focused=1") + APP, "inicio")
        self.assertEqual((203, 177127, 209), (sample["cpu_s"], sample["pss_kib"], sample["janky"]))
        self.assertEqual(0, parse(BATTERY, "referencia")["pid"])
        with self.assertRaises(ValueError):
            parse(BATTERY, "escritorio")

    def test_rejects_wrong_or_missing_focus_without_logging_other_apps(self):
        self.assertEqual(0, parse(BATTERY + APP, "escritorio")["main_focused"])
        with self.assertRaisesRegex(ValueError, "foco"):
            parse(BATTERY + APP, "inicio")
        with self.assertRaisesRegex(ValueError, "foco"):
            parse(BATTERY.replace("main_focused=0", "main_focused=1") + APP, "referencia")
        with self.assertRaisesRegex(ValueError, "main_focused"):
            parse(BATTERY.replace("main_focused=0", "") + APP, "escritorio")

    def test_rejects_power_and_sleep_even_if_status_says_discharging(self):
        for bad in ("USB", "AC", "Wireless", "Dock"):
            with self.assertRaises(ValueError):
                parse(BATTERY.replace(bad + " powered: false", bad + " powered: true"), "referencia")
        for bad in ("mWakefulness=Awake", "USB powered: false", "Charge counter: 3358000"):
            with self.assertRaises(ValueError):
                parse(BATTERY.replace(bad, ""), "referencia")

    def rows(self):
        return [dict(seconds=i * 60, scenario="inicio", pet="ginger", pid="12", charge_uah=3358000 - i * 2000,
                     temp_c=29, brightness=4, cpu_s=i * 2, pss_kib=102400,
                     since="999", frames=100 + i * 100, janky=1 + i * 2) for i in range(61)]

    def test_summarizes_one_hour_and_handles_missing_frame_metrics(self):
        rows = self.rows()
        self.assertEqual(dict(mAh=120, cpu_s=120, pss_MiB=100, jank_pct=2, brillo=4, temp_C=29), session(rows))
        for key in ("since", "janky", "frames"):
            rows = self.rows()
            rows[5][key] = ""
            self.assertIsNone(session(rows)["jank_pct"])

    def test_excludes_short_sessions_process_changes_and_resets(self):
        for key, value in [("pid", "2"), ("seconds", 101), ("cpu_s", 0), ("scenario", "escritorio")]:
            rows = self.rows()
            rows[4][key] = value
            with self.assertRaises(ValueError):
                session(rows)
        with self.assertRaises(ValueError):
            session(self.rows()[:-1])

    def test_rejects_recalibration_even_when_final_charge_is_lower(self):
        rows = self.rows()
        rows[6]["charge_uah"] += 204_000
        with self.assertRaisesRegex(ValueError, "contador de carga"):
            session(rows)

    def test_separates_species_ages_and_unlabelled_sessions(self):
        pets = ("moki", "taro", "patito", "bloop", "angel", "diablillo", "yuki", "menta", "tela")
        self.assertTrue(set(pets).issubset(PETS))
        rows = self.rows()
        groups = {series(dict(rows[0], pet=pet, stage=age))
                  for pet in pets for age in ("bebe", "adulto", "")}
        self.assertEqual(3 * len(pets), len(groups))
        self.assertEqual(series(rows[0]), series(dict(rows[0], stage="")))
        for row in rows:
            row.update(pet="moki", stage="bebe")
        self.assertEqual(120, session(rows)["mAh"])
        rows[30]["stage"] = "adulto"
        with self.assertRaises(ValueError):
            session(rows)


if __name__ == "__main__":
    unittest.main()
