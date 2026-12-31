import json
import os
import pathlib
import random
import re
import shutil
import subprocess
import sys
import time
import zipfile

HERE = pathlib.Path(__file__).resolve().parent
ROOT = HERE.parents[1]
sys.path.insert(0, str(ROOT / "tools"))
from environment import META, OWN_MODS, PLAYER_PROFILE, Game, jdk, write_args

WORK = ROOT / ".work/pacing"
LONGEST_RUN = 240
OWN_CONFIGS = tuple(name + ".json" for name in OWN_MODS)
FIXED_OPTIONS = {
    "fullscreen": "false",
    "preferredGraphicsBackend": '"vulkan"',
    "soundCategory_master": "0.0",
    "pauseOnLostFocus": "false",
}


def build_probe(game):
    classes = game.javac("fpsprobe", (HERE / "probe").rglob("*.java"), game.fabric_modules("fabric-rendering-v1"))
    mod = {"schemaVersion": 1, "id": "fpsprobe", "version": "1", "environment": "client", "mixins": ["fpsprobe.mixins.json"]}
    mixins = {"required": True, "package": "fpsprobe.mixin", "compatibilityLevel": "JAVA_25",
              "client": ["Frame", "Passes", "Blit", "Items"]}
    probe = WORK / "probe.jar"
    with zipfile.ZipFile(probe, "w") as z:
        for file in classes.rglob("*.class"):
            z.write(file, file.relative_to(classes).as_posix())
        z.writestr("fabric.mod.json", json.dumps(mod))
        z.writestr("fpsprobe.mixins.json", json.dumps(mixins))
    return probe


def mod_id(path):
    with zipfile.ZipFile(path) as z:
        return json.loads(z.read("fabric.mod.json"), strict=False)["id"]


def copy_mods(folder, removed, added, only=()):
    shutil.copytree(PLAYER_PROFILE / "mods", folder)
    if "freeframes" in removed:
        removed = {*removed, *OWN_MODS}
    missing = {*removed, *only} - {*OWN_MODS}
    for path in folder.glob("*.jar"):
        found = mod_id(path)
        missing.discard(found)
        if found in removed or only and found not in only:
            path.unlink()
    if missing:
        sys.exit(f"not installed: {', '.join(sorted(missing))}")
    for path in added:
        shutil.copyfile(path, folder / pathlib.Path(path).name)


def values(flags, prefix):
    return [flag[len(prefix):].split("~") for flag in flags if flag.startswith(prefix)]


def write_options(run, flags):
    text = (PLAYER_PROFILE / "options.txt").read_text(encoding="utf8")
    changes = dict(FIXED_OPTIONS)
    if "+nopacks" in flags:
        changes["resourcePacks"] = '["vanilla"]'
    changes.update(values(flags, "+opt:"))
    for key, value in changes.items():
        text = re.sub(rf"(?m)^{key}:.*$", lambda _: f"{key}:{value}", text)
    (run / "options.txt").write_text(text, encoding="utf8")


def write_configs(run, flags):
    for name, key, value in values(flags, "+cfg:"):
        path = run / "config" / name
        config = json.loads(path.read_text(encoding="utf8")) if path.exists() else {}
        *groups, last = key.split("/")
        entry = config
        for group in groups:
            entry = entry[group]
        if last not in entry and name not in OWN_CONFIGS:
            sys.exit(f"{name} has no {key}")
        entry[last] = json.loads(value)
        path.write_text(json.dumps(config), encoding="utf8")


def arguments(game, run, flags):
    width, height = next(iter(values(flags, "+res:")), ("1920", "1080"))
    recording = [
        "-XX:+UnlockDiagnosticVMOptions", "-XX:+DebugNonSafepoints", "-XX:FlightRecorderOptions:stackdepth=160",
        f"-XX:StartFlightRecording:filename={run / 'run.jfr'},settings={HERE / 'sample.jfc'}",
    ]

    def switch(on):
        return str(on).lower()

    return [
        "-Xmx6g", "-XX:+UseZGC", "-XX:+UseCompactObjectHeaders",
        *(recording if "+jfr" in flags else []),
        *(flag[len("+D:"):] for flag in flags if flag.startswith("+D:")),
        f"-Dprobe.dir={HERE}",
        f"-Dprobe.gpu={switch('+gpu' in flags)}",
        f"-Dprobe.quick={switch('+quick' in flags)}",
        f"-Dprobe.shot={switch('SHOT' in os.environ)}",
        "-Dfile.encoding=UTF-8", "-Dstdout.encoding=UTF-8",
        "--enable-native-access=ALL-UNNAMED", "--sun-misc-unsafe-memory-access=allow",
        "-Dfabric.log.disableAnsi=true", "-Dfabric.skipErrorGUI=true", f"-Dfabric.gameJarPath={game.jar}",
        f"-Dorg.lwjgl.system.SharedLibraryExtractPath={run / 'natives/lwjgl'}", f"-Djna.tmpdir={run / 'natives/jna'}",
        "-cp", os.pathsep.join(map(str, game.cp)), "net.fabricmc.loader.impl.launch.knot.KnotClient",
        "--username", "VkTest", "--uuid", "03cddf78532646b99ef6378088cb15b4", "--accessToken", "0",
        "--version", game.version, "--gameDir", str(run),
        "--assetsDir", str(META / "assets"), "--assetIndex", game.meta["assets"],
        "--width", width, "--height", height, "--quickPlaySingleplayer", "fps",
    ]


def play(run, limit):
    query = ["nvidia-smi", "--query-gpu=pstate,clocks.gr,clocks.mem,utilization.gpu,power.draw", "--format=csv,noheader", "-l", "2"]
    with (run / "console.log").open("wb") as log, (run / "smi.txt").open("wb") as clocks:
        game = subprocess.Popen([str(jdk() / "java"), "@args.txt"], cwd=run, env={**os.environ, "ALSOFT_DRIVERS": "null"},
                                stdout=log, stderr=subprocess.STDOUT, stdin=subprocess.DEVNULL)
        monitor = subprocess.Popen(query, stdout=clocks)
        try:
            game.wait(limit)
        except subprocess.TimeoutExpired:
            game.kill()
            game.wait()
        finally:
            monitor.kill()
    return game.returncode


def report(run, name, number, code, seconds):
    print("GPU", (run / "smi.txt").read_text().splitlines()[-6:-1:2])
    log = (run / "console.log").read_text("utf8", "replace")
    backend = re.search(r"graphics backend (\w+)", log)
    print(f"== {name} r{number} rc={code} {backend and backend[1]} {seconds:.0f}s {run.name}")
    print("\n".join(re.findall(r"PROBE (?!start).*", log)), flush=True)
    if "PROBE done" not in log:
        print("\n".join(log.splitlines()[-15:])[:3000], flush=True)


def run_case(game, probe, name, flags, number):
    run = WORK / "runs" / f"{name}-{number}-{int(time.time())}"
    copy_mods(run / "mods", {f[1:] for f in flags if f.startswith("-")}, [probe, *(f for f in flags if f[0] not in "-+")],
              next(iter(values(flags, "+only:")), ()))
    shutil.copytree(PLAYER_PROFILE / "config", run / "config", ignore=shutil.ignore_patterns("xaero*", "litematica*", "zombiesutils"))
    shutil.copytree(PLAYER_PROFILE / "resourcepacks", run / "resourcepacks")
    shutil.copytree(WORK / "world2", run / "saves/fps")
    (run / "natives").mkdir()
    write_options(run, flags)
    write_configs(run, flags)
    write_args(run / "args.txt", arguments(game, run, flags))
    start = time.time()
    asked = [int(flag.partition("=")[2]) for flag in flags if flag.startswith("+D:-Dprobe.seconds=")]
    code = play(run, LONGEST_RUN + sum(asked))
    report(run, name, number, code, time.time() - start)


def main():
    cases = []
    for case in sys.argv[2:]:
        name, _, flags = case.partition("=")
        cases.append((name, [flag for flag in flags.split(",") if flag]))
    game = Game("26.2", "0.20.1")
    probe = build_probe(game)
    for number in range(int(sys.argv[1])):
        random.Random(number).shuffle(cases)
        for name, flags in cases:
            run_case(game, probe, name, flags, number)


if __name__ == "__main__":
    main()
