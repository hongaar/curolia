"""Holds the native map's counters against their limits, for android-smoke.sh.

  android-map-budgets.py <device log> <map-budgets.json>

The app writes a line "Counters name=number ..." to the device log whenever the map draws
changed markers (MapPerf.kt). The last one counts the whole journey. Exit 1 when a counter is
over its limit, or when the log has no such line.
"""

import json
import re
import sys


def main(log_path, budgets_path):
    with open(log_path, errors="replace") as log:
        lines = [line for line in log if "CuroliaMap: Counters " in line]
    if not lines:
        print("The device log has no counters from the native map.")
        return 1
    counters = {name: int(value) for name, value in re.findall(r"(\w+)=(\d+)", lines[-1].split("Counters ", 1)[1])}
    with open(budgets_path) as budgets:
        limits = json.load(budgets)["journey"]
    over = False
    for name, limit in limits.items():
        actual = counters.get(name, 0)
        verdict = "ok" if actual <= limit else "OVER THE LIMIT"
        over = over or actual > limit
        print(f"  {name}: {actual} (limit {limit}) {verdict}")
    return 1 if over else 0


if __name__ == "__main__":
    sys.exit(main(*sys.argv[1:]))
