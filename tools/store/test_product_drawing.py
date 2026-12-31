import csv
from itertools import product
from pathlib import Path
from tempfile import TemporaryDirectory
import unittest

from compare_product_drawing import AURAS, LOOKS, MODES, collect, windows
from instrumentation_result import check_run
from tint_study import blocks


class ComparisonChecks(unittest.TestCase):
    def setUp(self):
        tmp = TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.root = Path(tmp.name)
        for i in ("1", "2", "3"):
            path = self.root / i
            path.mkdir()

    def log(self, method):
        for folder in self.root.iterdir():
            (folder / "log.txt").write_text(
                f"INSTRUMENTATION_STATUS: test={method}\nINSTRUMENTATION_STATUS_CODE: 1\n"
                f"INSTRUMENTATION_STATUS: test={method}\nINSTRUMENTATION_STATUS_CODE: 0\n"
                "OK (1 test)\nINSTRUMENTATION_CODE: -1\n")

    def test_junit_ok_does_not_override_skip_wrong_method_or_truncation(self):
        self.log("cycle")
        path = self.root / "1/log.txt"
        result = path.read_text()
        for invalid in (result.replace("CODE: 0", "CODE: -4"), result.replace("cycle", "other"),
                        result.split("INSTRUMENTATION_CODE:")[0], result + result):
            path.write_text(invalid)
            with self.assertRaises(ValueError):
                check_run(path, "cycle")

    def write(self, name, columns, rows, session="1"):
        with (self.root / session / name).open("w", newline="") as out:
            writer = csv.writer(out)
            writer.writerow(columns.split())
            writer.writerows(rows)

    def test_isolated_pixel_or_timing_changes_fail_the_comparison(self):
        self.log("stationaryCommandsBySlot")
        baseline = [(id_, size, bubble, step, 17) for size in (160, 404) for id_ in AURAS
                    for bubble in ("false", "true") for step in range(24)]
        draws = [(look, age, r, pos, MODES[(r + pos) % 6], 120, 600000)
                 for look in LOOKS for age in ("BABY", "ADULT") for r in range(6) for pos in range(6)]
        for session in ("1", "2", "3"):
            self.write("pixels.csv", "id size bubble step crc32", baseline, session)
            self.write("draw.csv", "look age round position mode frames thread_ns", draws, session)
        series, reference = collect(self.root)
        self.assertEqual(len(series["max"]), 108)
        self.assertEqual(set(series["max"].values()), {5.0})
        self.assertEqual(len(reference), 384)
        self.write("pixels.csv", "id size bubble step crc32", baseline[:-1] + [(*baseline[-1][:-1], 19)], "2")
        with self.assertRaisesRegex(ValueError, "pixel differences"):
            collect(self.root)
        self.write("draw.csv", "look age round position mode frames thread_ns", draws[:-1])
        with self.assertRaisesRegex(ValueError, "unbalanced"):
            collect(self.root)

    def test_process_change_draw_loss_and_reordering_invalidate_overlay(self):
        self.log("cycle")
        columns = "pid round look stage epoch mode ms cpu_ms draws requested"
        cases = list(product(LOOKS, ("BABY", "ADULT")))
        for session in ("1", "2", "3"):
            order = cases[::-1] if session == "2" else cases
            entries = [[1, 1, look, stage, epoch, MODES[(i+n) % 6], 1166, 25, 14, 14]
                       for i, (look, stage) in enumerate(order)
                       for epoch, n in enumerate((0, 1, 5, 2, 4, 3), 1)]
            self.write("stationary.csv", columns, entries, session)
        self.assertEqual(len(list(windows(self.root))), 18)
        for column, value in ((0, 3), (5, "invalid"), (8, 13)):
            broken = [r[:] for r in entries]
            broken[3][column] = value
            self.write("stationary.csv", columns, broken)
            with self.assertRaises(ValueError):
                list(windows(self.root))

    def test_colour_deck_covers_every_pair_and_balances_controls(self):
        sessions = blocks()
        self.assertEqual(len(sessions), 24)
        coverage = []
        for group in sessions:
            self.assertEqual(len(group), 30)
            self.assertEqual(sum(a == b for _, a, b in group), 3)
            self.assertEqual({pose for pose, _, _ in group}, set(range(24)))
            coverage.extend(tuple(t) for t in group if t[1] != t[2])
        self.assertCountEqual(coverage, product(range(24), (1, 2, 3), [0, *range(4, 12)]))


if __name__ == "__main__":
    unittest.main()
