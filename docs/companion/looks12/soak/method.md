# Prolonged memory and stability test on the OnePlus NE2213

## Method

The instrumented test is restricted to the disposable package `com.pixelpals.app.backupqaall12`. It selects each species, sets its stage and buys and equips its outfit with test currency when needed. It opens the real Home destination, starts the service and checks that the overlay pauses while the app is visible. It then closes the activity, verifies the Android launcher before and after the desktop observation and stops the service. Each visit uses a new activity and overlay in the same process. This stresses repeated creation and disposal. It does not keep a single window alive for hours.

The test checks the loaded motion artwork for every look, stage and surface, hardware acceleration, view attachment, the presence of a single overlay, its animation flag and redraw counts. A redraw is a view-tree draw callback, not a displayed frame. This test does not measure FPS or validate every animation pose.

Each visit records four memory samples per surface. An additional checkpoint follows teardown of every 24 visits. Only at these checkpoints does the test request garbage collection and finalization twice. The test tracks weak references to retired Home scenes and PetView windows. A zero count at a checkpoint means these particular objects are no longer reachable through the probes. Other allocations can persist. No heap dumps, personal data or screenshots are needed.

## Measurements

- `elapsed_ms` is Android elapsed real time since the start of the test. `wall_ms` is cumulative time in the current surface. `draws` is cumulative during the same observation.
- `pss_kib` is the Android process PSS, including the test runner and shared memory apportioned to this process. `native_kib` is native heap allocated size. `java_used_kib` is runtime total minus free. `graphics_kib` comes from Android's summary.graphics. The columns overlap and should not be added.
- `bitmap_kib` counts unique bitmaps in the main motion bank for the active host. It excludes other artwork, cached images, auxiliary poses and GPU copies. A constant value does not guarantee constant process memory.
- `old_home` and `old_desktop` count retired views still visible via weak references. While the app runs they may include views awaiting collection. Compare them on the `released` rows after teardown, separately per PID.

## Interrupted sessions

The initial ADB client terminated. The [runner exception](ui-automation.log) records a dead UiAutomation connection. Subsequent runs used an on-device command with its own output stream.

| Session | PID | Interval | Last sample | Complete rounds | Outcome |
| --- | ---: | ---: | ---: | ---: | --- |
| [Long visits](second.csv) | 27957 | 4 s | 32 min 47 s | 2 | [Launcher check failed](second.log) after the adult Gardener desktop visit. The first implementation could not distinguish a missing foreground record from a different foreground activity. |
| [Faster transitions](third.csv) | 10418 | 1.5 s | 16 min 10 s | 2 | [Another activity was foreground](third.log) after the adult Princess desktop visit. |
| [Final session](fourth.csv) | 20421 | 1.5 s | 16 min 54 s | 3 | [Another activity was foreground](fourth.log) during the fourth round, after the baby Explorer desktop samples. Android recorded launcher pause and another activity resuming. |

All three sessions ended via the instrumentation runner. Exclude these from full-run statistics and exclude their partial rounds from paired comparisons. All seven completed checkpoints had zero old views. The enhanced foreground check retries only when Android reports no top activity. It stops on a confirmed change of activity. The device was on USB power. This test does not assess battery life.

## Reproduction

From the repository root run `bash tools/looks12/build.sh qa`. Install both QA APKs on the selected OnePlus, grant the disposable package overlay access and return to the launcher. With `ANDROID_SERIAL` set, run `bash tools/looks12/soak.sh`. Keep the device free. If the host disconnects, rerun the script with the same output directory as its argument to retrieve the on-device log. Use `python3 tools/looks12/soak_report.py DIRECTORY` on a complete session to verify its PID, measurement order, coverage, timings, motion sizes and redraws. Remove only the test packages and their temporary runner logs after collection.
