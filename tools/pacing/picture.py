from pathlib import Path
import re
import sys

if sys.platform == "win32":
    sys.modules.setdefault("numpy", None)
from PIL import Image, ImageChops

MAX_CHANGED = 0.00003
MAX_SOLID = 8
VIEWS = range(3)


def compare(a, b):
    if a.size != b.size:
        raise ValueError(f"Frame size mismatch: {a.size} vs {b.size}")
    red, green, blue = ImageChops.difference(a, b).split()
    histogram = ImageChops.lighter(ImageChops.lighter(red, green), blue).histogram()
    total = sum(histogram)
    ratios = [sum(histogram[threshold + 1:]) / total for threshold in (0, 2, 8, 32)]
    peak = max(i for i, count in enumerate(histogram) if count)
    return ratios, peak


def check(directory):
    shots = directory / "screenshots"
    passed = True
    for view in VIEWS:
        with Image.open(shots / f"off{view}.png") as file:
            base = file.convert("RGB")
        for name, label, limit in (("on", "meshes", MAX_CHANGED), ("control", "control", 0.0)):
            with Image.open(shots / f"{name}{view}.png") as file:
                ratios, peak = compare(base, file.convert("RGB"))
            ok = ratios[1] <= limit and (limit > 0 or ratios[0] == 0)
            report = " ".join(f">{n}: {r:.5%}" for n, r in zip((0, 2, 8, 32), ratios))
            print(f"view {view} {label:<7} {report} max {peak} {'OK' if ok else 'FAIL'}")
            passed &= ok
    return moving(directory) and passed


def moving(directory):
    log = (directory / "console.log").read_text("utf-8", errors="replace")
    asked = re.findall(r"-Dprobe\.ages=(\d+)", (directory / "args.txt").read_text("utf-8", errors="replace"))
    found = re.findall(r"PROBE sweep (age=\d+ view=\d+ solid=(\d+) .*)", log)
    complete = not asked or len(found) == int(asked[-1]) * len(VIEWS)
    wrong = [line for line, solid in found if int(solid) > MAX_SOLID]
    if asked:
        print(f"moving {len(found)} moments, {len(wrong)} wrong {'OK' if complete and not wrong else 'FAIL'}", *wrong[:12], sep="\n  ")
    return complete and not wrong


if __name__ == "__main__":
    sys.exit(0 if check(Path(sys.argv[1])) else 1)
