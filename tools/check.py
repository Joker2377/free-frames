from __future__ import annotations

import argparse
import json
import re
import os
import shutil
import subprocess
import sys
import tempfile
import time
import zipfile
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

from build import filename, jar, tree, verify, version_layers
from environment import BUILD, DIST, META, OWN_MODS, PLAYER_PROFILE, ROOT, VERSIONS, Game, artifact, assets, jdk, layer_sources, sha, write_args

GAMETEST = "fabric-client-gametest-api-v1"
MARKERS = {
    "gametest": ["FREEFRAMES_GAMETEST_OK"],
    "audit": ["FREEFRAMES_AUDIT_OK"],
    "paths": ["FREEFRAMES_PATHS_OK"],
    "world": ["FREEFRAMES_WORLD_OK", "FREEFRAMES_HOP_OK", "FREEFRAMES_WORLD_REOPENED", "FREEFRAMES_COMMAND_OK", "FREEFRAMES_PREVIEW_OK"],
    "soak": ["FREEFRAMES_SOAK_OK"],
    "packs": ["FREEFRAMES_PACKS_OK"],
    "transit": ["FREEFRAMES_TRANSIT_OK"],
    "bench": ["FREEFRAMES_BENCH_OK"],
    "verify": ["FREEFRAMES_VERIFIED", "FREEFRAMES_SHAPES_OK", "FREEFRAMES_REPORT_OK", "FREEFRAMES_LAYOUT_OK",
               "FREEFRAMES_STITCH_OK", "FREEFRAMES_LISTED", "FREEFRAMES_FONTS_OK"],
    "startup": ["FREEFRAMES_STARTUP_OK"],
    "sidebar": ["FREEFRAMES_TEXT_OK"],
    "vulkan": ["FREEFRAMES_VULKAN_OK", "Using graphics backend Vulkan"],
}

WINDOWLESS = ("audit", "paths")


def fixture(g, mode, release):
    suite = {"startup": "verify", "sidebar": "verify", "world": "transit", "soak": "transit"}.get(mode, mode)
    src = ROOT / "tests" / suite
    name = f"test-{mode}-{os.getpid()}"
    layers = version_layers(g.version, src)
    classes = g.javac(name, layer_sources(*(layer / "java" for layer in layers)).values(), [release, *g.fabric_modules(), *([artifact(g.version, GAMETEST)] if mode == "gametest" else [])])
    output = g.dir / (name + ".jar")
    jar(output, {**tree(classes), **{name: data for layer in layers for name, data in tree(layer / "resources").items()}})
    shutil.rmtree(classes)
    (g.dir / (name + ".args")).unlink(missing_ok=True)
    return output


def prepare(g, mode, opts, host=None):
    v = g.version
    release = DIST / filename(v)
    verify(release, v)
    test = fixture(g, mode, release)
    folder = ROOT / "run" / v
    folder.mkdir(parents=True, exist_ok=True)
    instance = Path(tempfile.mkdtemp(prefix=("guest" if host else mode) + "-", dir=folder))
    mods = instance / "mods"
    mods.mkdir()
    (instance / "config").mkdir()
    shutil.move(test, mods / f"test-{mode}.jar")
    if opts.old_opengl:
        shutil.move(fixture(g, "oldgl", release), mods / "test-oldgl.jar")
    actual = release if opts.baseline else mods / release.name
    if not opts.baseline:
        shutil.copyfile(release, actual)
    plain_host = mode == "transit" and opts.stack == "local" and not host
    if opts.compat and not plain_host:
        add_compat(g, mods, opts.stack)
    elif mode == "gametest" or not opts.baseline:
        source = artifact(v, "oldest-fabric-api" if opts.oldest else "fabric-api")
        shutil.copyfile(source, mods / source.name)
    if mode == "gametest":
        for project in (GAMETEST, *(["sodium"] if opts.sodium else [])):
            source = artifact(v, project)
            shutil.copyfile(source, mods / source.name)
    for name in opts.beside:
        source = pinned_mod(name)
        shutil.copyfile(source, mods / name)
    if opts.disable:
        (instance / "config/freeframes.json").write_text(
            json.dumps({name: False for name in opts.disable}), encoding="utf-8")
    if mode in ("packs", "bench", "verify") or (mode == "transit" and not host):
        from packs import generate
        generate(g, instance, opts.heavy, missing_language=mode == "packs")
    options = ["pauseOnLostFocus:false", "maxFps:90", "enableVsync:false", "onboardAccessibility:false",
               "renderDistance:6", "simulationDistance:5", "lang:zh_tw", "guiScale:2", "soundCategory_master:0.0",
               "fullscreen:false", "showAutosaveIndicator:false", "tutorialStep:none", "narrator:0"]
    backend = opts.backend or ("vulkan" if mode == "vulkan" or opts.stack == "local" else None)
    if backend:
        with zipfile.ZipFile(g.jar) as z:
            data_version = json.loads(z.read("version.json"))["world_version"]
        options[:0] = [f"version:{data_version}", f'preferredGraphicsBackend:"{backend}"']
    (instance / "options.txt").write_text("\n".join(options) + "\n", encoding="utf-8")
    args = ["-Xms512m", "-Xmx3072m", "-Dfile.encoding=UTF-8", "-Dstdout.encoding=UTF-8",
            "-Dstderr.encoding=UTF-8", "--enable-native-access=ALL-UNNAMED", "--sun-misc-unsafe-memory-access=allow",
            "--add-exports=java.base/jdk.internal.misc=ALL-UNNAMED", "-Dfabric.log.disableAnsi=true",
            "-Dfabric.skipErrorGUI=true", "-Dfabric.gameJarPath=" + str(g.jar),
            "-Djava.awt.headless=" + ("true" if mode in WINDOWLESS else "false"),
            "-Dfreeframes.test.hash=" + sha(actual),
            "-Dfreeframes.test.disabled=" + ",".join(opts.disable),
            "-Dfreeframes.test.baseline=" + str(opts.baseline).lower(),
            "-Dfreeframes.test.heavy=" + str(opts.heavy).lower(),
            "-Dfreeframes.test.mode=" + mode,
            "-Dorg.lwjgl.system.SharedLibraryExtractPath=" + str(instance / "natives/lwjgl"),
            "-Djna.tmpdir=" + str(instance / "natives/jna"), "-Dio.netty.native.workdir=" + str(instance / "natives/netty")]
    if opts.processors:
        args.append(f"-XX:ActiveProcessorCount={opts.processors}")
    if v != "26.2":
        args.append("-XX:StackShadowPages=32")
    if mode == "transit":
        link = (host or instance) / "link"
        link.mkdir(exist_ok=True)
        args += ["-Dfreeframes.test.link=" + str(link), "-Dfreeframes.test.guest=" + str(bool(host)).lower()]
    if opts.refuse_copies:
        args.append("-Dfreeframes.test.refuseCopies=true")
    if mode == "gametest":
        args += ["-Dfabric.client.gametest=true", f"-Dfreeframes.test.sodium={str(opts.sodium).lower()}"]
    if mode == "soak":
        args.append(f"-Dfreeframes.test.rounds={opts.rounds}")
    if opts.latency and mode == "transit":
        args += [f"-Dfreeframes.test.latency={opts.latency}", f"-Dfreeframes.test.mbit={opts.mbit}"]
    if opts.screenshots and mode in ("world", "transit"):
        args.append("-Dfreeframes.test.captures=" + str(instance / "captures"))
    if opts.film and mode in ("world", "transit"):
        args.append("-Dfreeframes.test.film=" + str(instance / "film"))
    if not opts.compat and not opts.beside:
        args.append("-Dmixin.debug.countInjections=true")
    if opts.debug:
        args.extend(["-Dmixin.debug.verbose=true", "-Dmixin.dumpTargetOnFailure=true"])
    args += ["-cp", os.pathsep.join(map(str, g.cp)), "net.fabricmc.loader.impl.launch.knot.KnotClient",
             "--username", "LoadGuest" if host else "FreeFramesTest", "--version", v, "--gameDir", str(instance),
             "--assetsDir", str(assets(g)), "--assetIndex", g.meta["assets"], "--accessToken", "0",
             "--uuid", "f65f9885ff7848b48e480061dc3c3695" if host else "03cddf78532646b99ef6378088cb15b4",
             "--width", "854", "--height", "480"]
    write_args(instance / "launch.args", args)
    return instance


def add_installed(mods):
    for source in (PLAYER_PROFILE / "mods").glob("*.jar"):
        with zipfile.ZipFile(source) as z:
            mod = json.loads(z.read("fabric.mod.json"), strict=False)["id"]
        if mod not in OWN_MODS:
            shutil.copyfile(source, mods / source.name)
    shutil.copytree(PLAYER_PROFILE / "config", mods.parent / "config", dirs_exist_ok=True)


def pinned_mod(name):
    options = [ROOT / ".work/compat" / name, *(META.parent / "profiles").glob("*/mods/" + name)]
    expected = json.loads((ROOT / "tools/compat.json").read_bytes())["sha256"].get(name)
    source = next((p for p in options if p.is_file() and sha(p) == expected), None)
    if not source:
        raise FileNotFoundError("Test mod not found: " + name)
    return source


def add_compat(g, mods, group):
    if group == "local":
        return add_installed(mods)
    v = g.version
    pinned = json.loads((ROOT / "tools/compat.json").read_bytes())
    groups = pinned["groups"][v]
    if not any(name.startswith("fabric-api-") for name in groups.get(group, ())):
        for project in ["fabric-api", "modmenu"]:
            source = artifact(v, project)
            shutil.copyfile(source, mods / source.name)
    names = list(groups["modern" if group == "modern" else "common"])
    if group in ("extended", "polydium"):
        names.extend(groups[group])
    for name in names:
        shutil.copyfile(pinned_mod(name), mods / name)


def run(v, opts):
    mode = opts.mode
    g = Game(v, opts.loader or ("0.20.1" if opts.stack == "local" else None))
    instance = prepare(g, mode, opts)
    if mode == "transit":
        guest = prepare(g, mode, opts, host=instance)
        with ThreadPoolExecutor(max_workers=2) as pool:
            server = pool.submit(launch, g, opts, instance, instance)
            remote = pool.submit(launch, g, opts, guest, instance)
            return all([server.result(), remote.result()]), instance
    return launch(g, opts, instance), instance


def launch(g, opts, instance, host=None):
    v, mode = g.version, opts.mode
    print(f"{v} {mode} {instance}", flush=True)
    log = instance / "console.log"
    start = time.monotonic()
    with log.open("wb") as out:
        proc = subprocess.Popen([str(jdk() / "java"), "@launch.args"], cwd=instance,
                                env={**os.environ, "ALSOFT_DRIVERS": "null"},
                                stdout=out, stderr=subprocess.STDOUT, stdin=subprocess.DEVNULL)
        try:
            rc = proc.wait(timeout=opts.timeout or (120 if mode in WINDOWLESS else 300))
        except subprocess.TimeoutExpired:
            with (instance / "threads.txt").open("wb") as dump:
                try:
                    subprocess.run([str(jdk() / "jcmd"), str(proc.pid), "Thread.print"], cwd=instance,
                                   stdout=dump, stderr=subprocess.STDOUT, timeout=12)
                except subprocess.TimeoutExpired:
                    dump.write(b"The game did not answer.\n")
                finally:
                    proc.kill()
                    proc.wait()
            rc = -1
    text = log.read_text(encoding="utf-8", errors="replace")
    missing = [m for m in [*MARKERS[mode], *(["FREEFRAMES_OLD_OPENGL"] if opts.old_opengl else [])] if m not in text]
    failed = any(m in text for m in ("Mixin apply for mod", "Mixin transformation of ", "InvalidInjectionException", "InjectionError", "Entity meshes disabled", "---- Minecraft Crash Report ----", *(["Cannot draw "] if mode in ("paths", "gametest") else [])))
    ok = not rc and not missing and not failed
    if host and not ok:
        (host / "link/failed").touch()
    result = dict(game=v, loader=g.loader, mode=mode, ok=ok, returncode=rc,
                  seconds=round(time.monotonic()-start, 2), missing=missing,
                  sha256=None if opts.baseline else sha(instance / "mods" / filename(v)),
                  compat=opts.compat, stack=opts.stack, baseline=opts.baseline, heavy=opts.heavy,
                  disabled=opts.disable, role=("guest" if host != instance else "host") if host else None)
    if mode in ("bench", "verify"):
        result["packs"] = [sha(p) for p in sorted((instance / "resourcepacks").glob("fixture*.zip"))]
        result["fixture"] = sha(instance / "mods" / ("test-" + mode + ".jar"))
    if mode == "verify" and ok:
        result["verification"] = {file: sha(instance / file)
                                  for file in ("state-support.bin", "stitch-order.bin", "atlas.tsv", "resources.tsv", "fonts.bin")}
    (instance / "result.json").write_text(json.dumps(result, indent=2), encoding="utf-8")
    print(json.dumps({k: result[k] for k in ("game", "mode", "ok", "seconds", "missing", "stack", "role", "disabled")}), flush=True)
    if not ok:
        print("\n".join(text.splitlines()[-18:]), flush=True)
    return ok


if __name__ == "__main__":
    cli = argparse.ArgumentParser()
    cli.add_argument("mode", choices=MARKERS)
    cli.add_argument("versions", nargs="*", metavar="MC")
    cli.add_argument("--processors", type=int, choices=range(1, 129), metavar="N", help="simulate an N-thread JVM")
    cli.add_argument("--debug", action="store_true")
    cli.add_argument("--compat", action="store_true")
    cli.add_argument("--stack", choices=["common", "extended", "modern", "polydium", "local"])
    cli.add_argument("--beside", action="append", default=[], metavar="JAR", help="add one pinned mod of tools/compat.json")
    cli.add_argument("--sodium", action="store_true", help="gametest also uses the video settings of Sodium")
    cli.add_argument("--oldest", action="store_true", help="use the oldest supported Fabric API")
    cli.add_argument("--baseline", action="store_true")
    cli.add_argument("--heavy", action="store_true")
    source = (ROOT / "src/main/java/dev/freeframes/Feature.java").read_text(encoding="utf8")
    features = re.findall(r'\b[A-Z_]+\("([a-zA-Z]+)", (?:true|false)[,)]', source)
    cli.add_argument("--disable", action="append", default=[], choices=[*features, "all"])
    cli.add_argument("--compare", choices=[*features, "all"])
    cli.add_argument("--repeat", type=int, choices=range(1, 11), default=1)
    cli.add_argument("--screenshots", action="store_true")
    cli.add_argument("--film", action="store_true", help="record loading pages for tools/film.py")
    cli.add_argument("--backend", choices=["vulkan", "opengl"], help="instead of the choice of the game")
    cli.add_argument("--old-opengl", action="store_true", help="OpenGL 3.3 without newer extensions, like macOS")
    cli.add_argument("--refuse-copies", action="store_true", help="as if the driver could not copy the window")
    cli.add_argument("--rounds", type=int, default=10, help="how often soak reloads and reopens the world")
    cli.add_argument("--latency", type=int, metavar="MS", help="transit through a connection with this round trip")
    cli.add_argument("--mbit", type=int, default=8, help="bandwidth of that connection")
    cli.add_argument("--loader")
    cli.add_argument("--timeout", type=int)
    args = cli.parse_args()
    if "all" in args.disable:
        args.disable = features
    if args.old_opengl:
        args.backend = "opengl"
    if args.stack:
        args.compat = True
    elif args.compat:
        args.stack = "common"
    if args.stack == "local" and args.versions != ["26.2"]:
        cli.error("This stack only exists for 26.2.")
    if args.stack == "polydium" and "26.2" in args.versions:
        cli.error("On 26.2, Polydium is covered by the local stack.")
    if args.baseline and (args.mode != "bench" or args.compat):
        cli.error("--baseline only works with bench and without other mods.")
    if args.heavy and args.mode not in ("bench", "verify"):
        cli.error("--heavy only works with bench and verify.")
    if args.compare and (args.disable or args.baseline or args.mode not in ("startup", "verify", "bench")):
        cli.error("--compare only works with startup, verify and bench, and not together with --disable or --baseline.")
    results = []
    for v in args.versions or VERSIONS:
        groups = [args.disable]
        if args.compare:
            groups = [[], features if args.compare == "all" else [args.compare]]
        for repeat in range(args.repeat):
            verified = []
            for flags in (groups if repeat % 2 == 0 else reversed(groups)):
                passed, instance = run(v, argparse.Namespace(**{**vars(args), "disable": flags}))
                results.append(passed)
                if passed and args.compare and args.mode == "verify":
                    verified.append(json.loads((instance / "result.json").read_bytes())["verification"])
                if not results[-1] and args.repeat > 1:
                    sys.exit(1)
            if len(verified) == 2:
                same = verified[0] == verified[1]
                print("Output hashes", "identical" if same else f"DIFFER {verified}", flush=True)
                results.append(same)
    sys.exit(0 if all(results) else 1)
