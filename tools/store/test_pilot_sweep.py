import csv
from pathlib import Path
from tempfile import TemporaryDirectory
import unittest

from verify_pilot_sweep import MODES, PASSES, check_scale, timed_window, variants


class PilotSweepChecks(unittest.TestCase):
    def setUp(self):
        tmp = TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.root = Path(tmp.name)

    def test_incomplete_pairs_and_wrong_surface_cannot_count_as_live(self):
        marker = self.root / "00-CORGI-baby-base.ok"
        marker.write_text("home")
        with self.assertRaises(ValueError):
            list(variants(self.root))
        with self.assertRaisesRegex(ValueError, "Missing windows: 47"):
            list(variants(self.root, rooms_only=True))
        marker.write_text("home,desktop")
        with self.assertRaisesRegex(ValueError, "Missing windows: 94"):
            list(variants(self.root))

    def test_device_scale_cannot_be_mixed_with_the_original_fixture(self):
        folders = ("contour", "trails")
        for folder in folders:
            path = self.root / folder
            path.mkdir()
            (path / "scale.tsv").write_text("deviceScale\tdensityDpi\tspritePx\ntrue\t480\t240\n")
        check_scale(self.root, folders)
        (self.root / "trails/scale.tsv").write_text("deviceScale\tdensityDpi\tspritePx\nfalse\t480\t288\n")
        with self.assertRaisesRegex(ValueError, "Mixed"):
            check_scale(self.root, folders)

    def make_window(self, session="forward", change=None):
        folder = self.root / session
        folder.mkdir(exist_ok=True)
        prefix = folder / "00-CORGI-baby-base-home"
        with prefix.with_suffix(".csv").open("w") as out:
            writer = csv.writer(out)
            writer.writerow("id pid ms thermal graphicsKb cpuMs nativeKb pssKb active draws startNs endNs".split())
            for i, index in enumerate((0, 1, 7, 2, 6, 3, 5, 4)):
                t = 500_000_000 * (i + 1)
                row = [MODES[(index + PASSES[session]) % 8], 123, 480, 1, 50, 20, 42, 300, "true", 15, t, t + 480_000_000]
                if i == 1 and change:
                    row[change[0]] = change[1]
                writer.writerow(row)
        prefix.with_name(prefix.name + "-frames.csv").write_text(
            "intended,completed,deadline\n"
            "500000000,518000000,516000000\n"
            "500000000,519000000,516000000\n"
            "540000000,9223372036854775807,560000000\n"
            "980000000,992000000,996000000\n")
        return prefix

    def test_repeated_frame_stats_do_not_double_count_or_include_setup(self):
        for session in PASSES:
            windows = list(timed_window(self.make_window(session)))
            self.assertEqual(len(windows), 8)
            self.assertEqual(windows[0][1], [(500000000, 519000000, 516000000)])
            self.assertTrue(all(not frames for _, frames in windows[1:]))

    def test_wrong_order_pid_duration_thermal_and_overlap_are_rejected(self):
        for change in ((0, "off"), (1, 99), (2, 479), (3, 3), (10, 510000000)):
            with self.subTest(change=change), self.assertRaises(ValueError):
                list(timed_window(self.make_window(change=change)))


if __name__ == "__main__":
    unittest.main()
