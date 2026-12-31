"""FPS while turning between 60 armored players or above terrain, on any supported version. Run nothing else at the same time."""
import argparse
import json
import random
import re
import shutil
import statistics
import subprocess
import sys
import time
import zipfile

import java_run
from java_run import HERE, ROOT, WORK
from build import filename
from environment import DIST, VERSIONS, Game, artifact

MOUSE_SECONDS = 70


def build_probe(game):
    classes = game.javac("turning", (HERE / "turning").rglob("*.java"), game.fabric_modules())
    probe = WORK / f"turning-{game.version}.jar"
    with zipfile.ZipFile(probe, "w") as z:
        for file in classes.rglob("*.class"):
            z.write(file, file.relative_to(classes).as_posix())
        z.writestr("fabric.mod.json", json.dumps({"schemaVersion": 1, "id": "turning", "version": "1", "environment": "client", "mixins": ["turning.mixins.json"]}))
        z.writestr("turning.mixins.json", json.dumps({"required": True, "package": "turning.mixin", "compatibilityLevel": "JAVA_25", "client": ["FrameMixin"]}))
    return probe


def play(game, probe, case, disabled, args):
    run = WORK / "runs" / f"turning-{game.version}-{case}-{int(time.time())}"
    (run / "mods").mkdir(parents=True)
    (run / "config").mkdir()
    (run / "natives").mkdir()
    mods = [probe, artifact(game.version, "fabric-api"), *([] if args.no_sodium else [artifact(game.version, "sodium")]), *args.beside]
    if case != "absent":
        mods.append(DIST / filename(game.version))
        (run / "config/freeframes.json").write_text(json.dumps({key: False for key in disabled}), encoding="utf8")
    for mod in mods:
        shutil.copyfile(mod, run / "mods" / mod.name)
    shutil.copytree(WORK / "world2", run / "saves/fps")
    java_run.write_options(run, ["+nopacks", f'+opt:preferredGraphicsBackend~"{args.backend}"', "+opt:particles~2"])
    arguments = java_run.arguments(game, run, [])
    arguments[:0] = [f"-Dturning.scenes={HERE}", f"-Dturning.players={str(args.scene == 'players').lower()}"]
    java_run.write_args(run / "args.txt", arguments)
    mouse = subprocess.Popen([sys.executable, str(HERE / "mouse.py"), str(MOUSE_SECONDS)], stdout=subprocess.DEVNULL)
    try:
        code = java_run.play(run, java_run.LONGEST_RUN)
    finally:
        mouse.kill()
    log = (run / "console.log").read_text("utf8", "replace")
    found = re.search(r"TURNING average=(\d+) low=(\d+) .*", log)
    backend = re.search(r"graphics backend (\w+)", log)
    print(game.version, args.scene, case, backend and backend[1], found[0] if found else f"failed with code {code:#x} {run.name}", flush=True)
    return (int(found[1]), int(found[2])) if found else None


def main():
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument("versions", nargs="+", choices=VERSIONS)
    cli.add_argument("--scene", choices=["players", "terrain"], default="players")
    cli.add_argument("--rounds", type=int, default=3)
    cli.add_argument("--without", action="append", default=[], metavar="SWITCH", help="also measure with this switch off")
    cli.add_argument("--beside", action="append", default=[], type=lambda name: ROOT / ".work/compat" / name, metavar="JAR")
    cli.add_argument("--no-sodium", action="store_true")
    cli.add_argument("--backend", choices=["vulkan", "opengl"], default="vulkan")
    args = cli.parse_args()
    cases = {"absent": [], "full": [], **{"no-" + key: [key] for key in args.without}}
    for version in args.versions:
        game = Game(version)
        probe = build_probe(game)
        results = {case: [] for case in cases}
        for number in range(args.rounds):
            order = list(cases)
            random.Random(number).shuffle(order)
            for case in order:
                if found := play(game, probe, case, cases[case], args):
                    results[case].append(found)
        for case, found in results.items():
            if found:
                print(f"{version} {args.scene} {case}: average {statistics.median(a for a, _ in found):.0f}, 1% low {statistics.median(b for _, b in found):.0f} ({len(found)} rounds)", flush=True)


if __name__ == "__main__":
    main()
