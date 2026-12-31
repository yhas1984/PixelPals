"""Verify a single AndroidJUnitRunner execution using the raw output of am instrument -w -r."""


def check_run(path, method):
    lines = path.read_text(encoding="utf-8").splitlines()

    def values(prefix):
        return [line[len(prefix):].strip() for line in lines if line.startswith(prefix)]

    # JUnit can report OK (1 test) even if an assumption skipped that test.
    if (values("INSTRUMENTATION_STATUS: test=") != [method, method] or
            values("INSTRUMENTATION_STATUS_CODE:") != ["1", "0"] or
            values("INSTRUMENTATION_CODE:") != ["-1"] or lines.count("OK (1 test)") != 1):
        raise ValueError(f"{path}: missing, skipped or incomplete {method} test")
