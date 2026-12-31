"""Small synthetic fixtures for the device report checks. No QA evidence is generated."""
import contextlib
import csv
import io
import tempfile
import unittest
from pathlib import Path

from summarize_product_run import LOOKS, fixed_report, hwui_report


class MeasurementsTest(unittest.TestCase):
    def setUp(self):
        temporary = tempfile.TemporaryDirectory()
        self.addCleanup(temporary.cleanup)
        self.folder = Path(temporary.name)

    def test_android_counters_must_belong_to_measured_process(self):
        (self.folder / "hwui.txt").write_text(
            "** Graphics info for pid 80 [example] **\n"
            "Total frames rendered: 80\nJanky frames: 4 (5.00%)\n95th percentile: 17ms\n"
        )
        with self.assertRaisesRegex(ValueError, "different process"):
            hwui_report(self.folder, "8")
        with contextlib.redirect_stdout(io.StringIO()) as out:
            hwui_report(self.folder, "80")
        self.assertIn("HWUI\t80\t4\t5.0\t17", out.getvalue())

    def test_steady_sample_detects_mixed_process_and_missing_draws(self):
        samples = [[100, 1, look, stage, epoch, mode, 1167, 120, 14, 14]
                   for look in [LOOKS[i] for i in [0, 1, 2, 6, 7, 11]]
                   for stage in ("BABY", "ADULT")
                   for epoch, mode in enumerate(["off", "max", "max", "off"], 1)]

        def produce():
            with (self.folder / "stationary.csv").open("w", newline="") as stream:
                writer = csv.writer(stream)
                writer.writerow("pid round look stage epoch mode ms cpu_ms draws requested".split())
                writer.writerows(samples)
            fixed_report(self.folder)

        with contextlib.redirect_stdout(io.StringIO()) as out:
            produce()
        self.assertEqual(2, out.getvalue().count("\t336\t336"))
        samples[-1][0] = 101
        with self.assertRaisesRegex(ValueError, "incomplete stationary sequence"):
            produce()
        samples[-1][0] = 100
        samples[-1][-2] = 0
        with self.assertRaisesRegex(ValueError, "incomplete frame window"):
            produce()
