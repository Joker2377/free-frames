import json
import os
import pathlib
import random
import re
import statistics
import subprocess
import sys

HERE = pathlib.Path(__file__).resolve().parent
COMMON = "+opt:particles~2,+opt:fullscreen~false,+D:-Dprobe.fight=true"
ENV = {**os.environ, "FREEFRAMES_OFFLINE": "1"}
KEYS = ("avg", "low1", "p99", "tick_ms", "tick_frame_ms")


def measure(name, flags):
    if "probe.scene=" not in flags:
        flags += ",+D:-Dprobe.scene=geared"
    seconds = int((re.search(r"probe\.seconds=(\d+)", flags) or [0, 10])[1]) + 37
    options = dict(stdout=subprocess.PIPE, text=True, encoding="utf8", errors="replace", env=ENV)
    mouse = subprocess.Popen([sys.executable, str(HERE / "mouse.py"), str(seconds)], **options)
    game = subprocess.run([sys.executable, "-X", "utf8", str(HERE / "java_run.py"), "1", f"{name}={flags},{COMMON}"], **options)
    moved = re.search(r"sent (\d+)", mouse.communicate()[0])
    found = re.search(r"PROBE pvp (\{.*)", game.stdout)
    if not found or "PROBE done" not in game.stdout or " rc=0 " not in game.stdout:
        print(game.stdout[-2000:])
        return None, "game failed"
    result = json.loads(found[1])
    if not moved or int(moved[1]) < 500 * (seconds - 27):
        return result, "mouse input missing, window was probably covered"
    return result, None


def main():
    cases = [(c.partition("=")[0], c.partition("=")[2] or "+user") for c in sys.argv[2:]]
    results = {name: [] for name, _ in cases}
    for i in range(int(sys.argv[1])):
        random.Random(i).shuffle(cases)
        for name, flags in cases:
            result, problem = measure(name, flags)
            print(name, i, {k: result[k] for k in KEYS} if result else "", "INVALID " + problem if problem else "", flush=True)
            if not problem:
                results[name].append(result)
    print("\nmedian            runs " + "".join(f"{k:>14}" for k in KEYS))
    for name, runs in results.items():
        values = "".join(f"{statistics.median(r[k] for r in runs):14.3f}" for k in KEYS) if runs else "  no valid run"
        print(f"{name:18}{len(runs):4} {values}")
    return 0 if all(results.values()) else 1


if __name__ == "__main__":
    sys.exit(main())
