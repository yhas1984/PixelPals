#!/usr/bin/env python3
"""Build Bloop's four starters with the same reviewed boundaries as the audit."""
from pathlib import Path
import subprocess
import sys

if __name__ == "__main__":
    compiler = Path(__file__).resolve().parents[1] / "companion/third_group_objects.py"
    subprocess.run([sys.executable, compiler, "bloop"], check=True)
