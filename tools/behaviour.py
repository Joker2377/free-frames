from __future__ import annotations

import argparse
import io
import itertools
import json
import os
import re
import shutil
import subprocess
import sys
import threading
import time
import zipfile
from collections import Counter
from concurrent.futures import ThreadPoolExecutor
from math import sqrt
from pathlib import Path

if sys.platform == "win32":
    sys.modules.setdefault("numpy", None)
from PIL import Image, ImageChops, ImageFilter

sys.path.insert(0, str(Path(__file__).parent / "pacing"))
import conflicts
import java_run
import packs
from environment import PLAYER_PROFILE, ROOT, WORK, Game, sha

GAME = "26.2"
FABRIC_API = "P7dR8mSH"
HOME = WORK / "behaviour"
SOURCES = ROOT / "tools/behaviour-probe"
CANDIDATE = WORK / "perf/candidate.jar"
LOCK = WORK / "perf/LOCK"
BUSY = ("gate.py", "compare.py", "rubric.py")
MOST_GAMES = 4
LIMIT = 200
MAX_AGE = 240
STRONGEST_NOISE = 2
MAX_CHANGED = 0.0002
ACCOUNT = re.compile("authlib|MinecraftClientHttp|Realms|JWT|dev/freeframes|pack metadata|JsonParse|DataResult|NONE")
SLUGS = {"yet_another_config_lib_v3": "yacl", "cloth-config2": "cloth-config", "fabric": "fabric-api",
         "player-animator": "playeranimator", "architectury": "architectury-api"}
UNMASKED = 10
PASSED = ("pass", "aside", "cautious")
MAX_CLEAR = 0.000045
CLEAR = 8
BURST = 4
ROUNDS = 3
SURVEYED = ROOT / "build/checks/conflicts-all.json"
RISK = {"low": 1, "job": 1, "medium": 3, "high": 5, "declared": 7}
PICTURED_AREAS = {"ITEM_MESHES", "MODEL_MESHES", "PLAYER_MESHES", "AMBIENT", "SIDEBAR"}
PICTURED = {"MESHES", "AMBIENT", "SIDEBAR"}
VISIBLE = {"mobs", "equipment", "cursed", "decoration", "adventure", "minigame"}
MIXIN_TROUBLE = re.compile(r"Mixin apply.*failed|InvalidInjection|InvalidMixin|MixinApplyError|MixinTransformerError|Critical injection failure|InjectionError")
OPTIONS = {
    "version": 4903, "preferredGraphicsBackend": '"vulkan"', "fullscreen": "false", "enableVsync": "false", "maxFps": 260, "guiScale": 2,
    "renderDistance": 6, "simulationDistance": 5, "particles": 0, "renderClouds": '"false"', "bobView": "false", "fovEffectScale": "0.0",
    "pauseOnLostFocus": "false", "soundCategory_master": "0.0", "tutorialStep": "none", "onboardAccessibility": "false", "narrator": 0,
    "skipMultiplayerWarning": "true", "joinedFirstServer": "true", "inactivityFpsLimit": '"minimized"', "musicToast": '"never"', "lang": "en_us",
    "chunkSectionFadeInTime": "0.0", "vignette": "false", "resourcePacks": '["vanilla","fabric","file/styled-folder","file/styled.zip"]',
}
FPS_COUNTER = ("sodium-extra-options.json", "extra_settings/show_fps", "false")
launching = threading.Lock()
serial = itertools.count(time.time_ns() // 1_000_000)


def build_probe(game):
    classes = game.javac("behaviour", SOURCES.rglob("*.java"))
    mixins = sorted(path.stem for path in (SOURCES / "behaviour/mixin").glob("*.java"))
    HOME.mkdir(parents=True, exist_ok=True)
    probe = HOME / f"probe-{os.getpid()}.jar"
    with zipfile.ZipFile(probe, "w") as z:
        for file in classes.rglob("*.class"):
            z.write(file, file.relative_to(classes).as_posix())
        z.writestr("fabric.mod.json", json.dumps({"schemaVersion": 1, "id": "behaviour", "version": "1", "environment": "client", "mixins": ["behaviour.mixins.json"]}))
        z.writestr("behaviour.mixins.json", json.dumps({"required": True, "package": "behaviour.mixin", "compatibilityLevel": "JAVA_25", "client": mixins}))
    return probe


def best(project, pinned=None):
    listed = conflicts.ask(f"project/{project}/version", MAX_AGE, loaders=["fabric"], game_versions=list(conflicts.VERSIONS), include_changelog="false")
    fits = [v for v in listed if GAME in v["game_versions"] and v["files"]]
    return max(fits, key=lambda v: (v["id"] == pinned, v["version_type"] == "release", v["date_published"])) if fits else None


def fetched(version):
    file = next((f for f in version["files"] if f["primary"]), version["files"][0])
    path, problem = conflicts.download(file)
    if problem:
        raise OSError(problem)
    return path, file["filename"]


def resolve(projects):
    jars, waiting = {}, [(project, None) for project in reversed(projects)]
    while waiting:
        project, pinned = waiting.pop()
        version = best(project, pinned)
        if not version:
            raise LookupError(f"{project} 沒有 {GAME} 的 Fabric 版本")
        if version["project_id"] in jars and version["id"] != pinned:
            continue
        found = *fetched(version), version["version_number"]
        if jars.get(version["project_id"]) == found:
            continue
        jars[version["project_id"]] = found
        waiting += [(d["project_id"], d["version_id"] if d["project_id"] != FABRIC_API else None)
                    for d in version["dependencies"] if d["dependency_type"] == "required" and d["project_id"]]
    return jars


def supplied(mod):
    try:
        return resolve([SLUGS.get(mod, mod.replace("_", "-"))])
    except (LookupError, OSError, subprocess.CalledProcessError):
        return {}


def mod_ids(jar):
    with zipfile.ZipFile(io.BytesIO(jar) if isinstance(jar, bytes) else jar) as z:
        if "fabric.mod.json" not in z.namelist():
            return set()
        meta = conflicts.read_json(z, "fabric.mod.json")
        nested = [j["file"] for j in meta.get("jars") or [] if j["file"] in z.namelist()]
        return {meta["id"]}.union(*(mod_ids(z.read(name)) for name in nested))


def wait_until_free():
    question = "(Get-CimInstance Win32_Process -Filter \"Name like 'python%' or Name='java.exe'\").CommandLine"
    while True:
        running = subprocess.run(["powershell", "-NoProfile", "-Command", question], capture_output=True, text=True, errors="replace").stdout
        busy = any(re.search(rf"[\\/ ]{re.escape(name)}\b", running) for name in BUSY)
        free = "FREEFRAMES_GATE" in os.environ or not LOCK.exists() and not busy
        if free and running.count("@args.txt") < MOST_GAMES:
            return
        time.sleep(10)


def feature_keys():
    return re.findall(r'^\s+[A-Z_]+\("(\w+)"', (conflicts.SOURCE / "Feature.java").read_text("utf-8"), re.M)


class Bench:
    def __init__(self, args):
        self.args = args
        self.game = Game(GAME, "0.20.1")
        self.probe = build_probe(self.game)
        with zipfile.ZipFile(args.jar) as z:
            if (found := json.loads(z.read("fabric.mod.json"))["id"]) != "freeframes":
                raise SystemExit(f"{args.jar} 的模組 id 是 {found}，探針無法切換它的功能")
        self.key = sha(args.jar)
        self.jar = HOME / "jars" / (self.key + ".jar")
        self.jar.parent.mkdir(exist_ok=True)
        shutil.copyfile(args.jar, self.jar)
        self.features = feature_keys()
        self.masks = HOME / "masks" / "-".join([args.backend, *(["sodium"] if args.sodium else []), *(["player"] if args.player else [])])
        self.always = ["fabric-api", *(["sodium"] if args.sodium else []), *args.extra]

    def prepare(self, name, mode, jars):
        run = HOME / "runs" / f"{name[:40]}-{mode}-{next(serial)}"
        (run / "natives").mkdir(parents=True)
        if self.args.player:
            shutil.copytree(PLAYER_PROFILE / "mods", run / "mods", ignore=shutil.ignore_patterns("FreeFrames*", "LoadWeave*"))
            shutil.copytree(PLAYER_PROFILE / "config", run / "config")
            if (run / "config" / FPS_COUNTER[0]).is_file():
                java_run.write_configs(run, ["+cfg:" + "~".join(FPS_COUNTER)])
        else:
            (run / "mods").mkdir()
            (run / "config").mkdir()
        installed = {java_run.mod_id(p) for p in (run / "mods").glob("*.jar")}
        for path, filename, _ in jars.values():
            if java_run.mod_id(path) not in installed:
                shutil.copyfile(path, run / "mods" / filename)
        shutil.copyfile(self.probe, run / "mods/behaviour-probe.jar")
        if mode != "absent":
            shutil.copyfile(self.jar, run / "mods/freeframes.jar")
            (run / "config/freeframes.json").write_text(json.dumps(dict.fromkeys(self.features, mode in ("on", "forced"))), "utf-8")
        shutil.copytree(java_run.WORK / "world2", run / "saves/fps")
        packs.styled(packs.resource_version(self.game.jar), run / "resourcepacks")
        options = dict(OPTIONS, preferredGraphicsBackend=f'"{self.args.backend}"')
        (run / "options.txt").write_text("".join(f"{k}:{v}\n" for k, v in options.items()), "utf-8")
        if self.args.shader:
            path, filename = fetched(shader(self.args.shader))
            (run / "shaderpacks").mkdir()
            shutil.copyfile(path, run / "shaderpacks" / filename)
            (run / "config/iris.properties").write_text(f"enableShaders=true\nshaderPack={filename}\n", "utf-8")
        flags = ["+res:1280~720", "+D:-Dfabric.noGui=true", f"+D:-Dbehaviour.forced={str(mode == 'forced').lower()}", f"+D:-Dbehaviour.shaders={str(bool(self.args.shader)).lower()}"]
        arguments = ["-Xmx3g" if a == "-Xmx6g" else a for a in java_run.arguments(self.game, run, flags)]
        java_run.write_args(run / "args.txt", arguments)
        return run

    def play(self, name, mode, jars):
        run = self.prepare(name, mode, jars)
        with launching:
            wait_until_free()
        code = java_run.play(run, LIMIT + (120 if self.args.player or self.args.shader else 0))
        for folder in ("mods", "saves", "natives"):
            shutil.rmtree(run / folder, ignore_errors=True)
        return Run(run, code, mode)


def shader(project):
    listed = conflicts.ask(f"project/{project}/version", MAX_AGE, loaders=["iris"], include_changelog="false")
    return max((v for v in listed if GAME in v["game_versions"]), key=lambda v: (v["version_type"] == "release", v["date_published"]))


class Run:
    def __init__(self, folder, code, mode):
        self.folder, self.code, self.mode = folder, code, mode
        self.log = (folder / "console.log").read_text("utf-8", "replace")
        self.done = "PROBE done" in self.log

    def problems(self):
        found = []
        if not self.done:
            found.append("沒有完成：" + self.reason())
        elif self.code:
            found.append(f"結束碼 {self.code}")
        found += sorted({re.sub(r"^\[[\d:]+\] ", "", line)[:300] for line in self.log.splitlines() if MIXIN_TROUBLE.search(line)})[:5]
        if "PROBE meshes failed" in self.log:
            found.append("實體網格在執行中停用")
        enabled = {r["when"]: r["enabled"] for r in self.meshes()["reports"]}
        if enabled.get("with-shaders"):
            found.append("使用光影時實體網格沒有停用")
        if enabled.get("without-shaders") is False and self.features().get("MESHES") and not PICTURED_AREAS & self.yields().keys():
            found.append("關閉光影後實體網格沒有恢復")
        found += sorted({re.sub(r"^\[[\d:]+\] ", "", line)[:300] for line in self.log.splitlines() if "Error loading class: dev/freeframes" not in line
                         and (re.search(r"/(WARN|ERROR|FATAL)\]", line) and "freeframes" in line.lower() or re.match(r"\s+at .*dev\.freeframes", line))})[:5]
        return found

    def reason(self):
        lines = self.log.splitlines()
        telling = [l for l in lines if not ACCOUNT.search(l) and re.search(r"requires|Incompatible mods|PROBE broken|PROBE waiting|Exception|Error", l)]
        return " | ".join(l.strip()[:200] for l in telling[:3] + telling[-1:]) or "逾時或當機"

    def quarrelling(self):
        return set(re.findall(r"Mod '[^']*' \(([\w-]+)\)", self.log)) if "Incompatible mods found" in self.log else set()

    def missing(self):
        return set(re.findall(r"requires .*? of (?:mod )?(?:'[^']*' \()?([\w-]+)\)?, which is missing", self.log)) - {"minecraft", "java", "fabricloader"}

    def shots(self, view, group):
        return sorted((self.folder / "screenshots").glob(f"{view}-{group}*.png"))

    def views(self):
        return sorted({p.name.rsplit("-", 1)[0] for p in (self.folder / "screenshots").glob("*.png")})

    def effects(self):
        totals = {}
        for weather, state, asked, counts in re.findall(r"PROBE effects (\w+) (\w+) (\d+) (.*)", self.log):
            for what, count in json.loads(counts).items():
                totals.setdefault((weather, what), {"on": 0, "off": 0})[state] += count
        return totals

    def guests(self):
        return [int(n) for n in re.findall(r"PROBE guests entities=(\d+) items=(\d+)", self.log + "PROBE guests entities=0 items=0")[0]]

    def facts(self):
        return dict(re.findall(r"PROBE fact (\S+) (\S+)", self.log))

    def features(self):
        return {name: active == "true" for name, active in re.findall(r"PROBE feature (\w+) (true|false)", self.log)}

    def yields(self):
        return {area: mods.split(", ") for area, mods in re.findall(r"PROBE yields (\w+) \[(.+)\]", self.log)}

    def meshes(self):
        parts = dict(re.findall(r"PROBE part (\w+) (\w+)", self.log))
        counts = re.findall(r"PROBE meshes (\S+) enabled=(\w+) models=(\d+) items=(\d+)", self.log)
        return dict(parts=parts, reports=[dict(when=w, enabled=e == "true", models=int(m), items=int(i)) for w, e, m, i in counts])


def bounds(paths):
    low = high = None
    for path in paths:
        with Image.open(path) as file:
            image = file.convert("RGB")
        low, high = (ImageChops.darker(low, image), ImageChops.lighter(high, image)) if low else (image, image)
    return low, high


def share(image, noise=STRONGEST_NOISE):
    red, green, blue = image.split()
    histogram = ImageChops.lighter(ImageChops.lighter(red, green), blue).histogram()
    return sum(histogram[noise + 1:]) / sum(histogram)


def compare(one, other):
    low, high = bounds(one)
    low2, high2 = bounds(other)
    if low.size != low2.size:
        raise ValueError(f"{low.size} {low2.size}")
    gap = ImageChops.lighter(ImageChops.subtract(low, high2), ImageChops.subtract(low2, high))
    return dict(changed=share(gap), clear=share(gap, CLEAR), restless=[share(ImageChops.subtract(high, low)), share(ImageChops.subtract(high2, low2))]), gap


def excessive(view, allowance=1):
    return view["changed"] > MAX_CHANGED * allowance or view["clear"] > MAX_CLEAR * allowance


def pictures(ones, group, others, group2, masks=None, skipped=None):
    views, wrong = {}, []
    for view in sorted(set(ones[0].views()) & set(others[0].views())):
        if skipped and view.startswith(skipped):
            continue
        views[view], gap = compare([p for run in ones for p in run.shots(view, group)], [p for run in others for p in run.shots(view, group2)])
        if masks and (mask := masks / (view + ".png")).is_file():
            with Image.open(mask) as file:
                gap = ImageChops.multiply(gap, file.convert("RGB"))
            views[view] |= dict(changed=share(gap), clear=share(gap, CLEAR))
        unmasked = masks and view == "guests"
        random_look = unmasked and min(views[view]["restless"]) > views[view]["changed"]
        if excessive(views[view], UNMASKED if unmasked else 1) and not random_look:
            wrong.append(f"畫面 {view} 有 {views[view]['changed']:.4%} 不同，其中明顯的 {views[view]['clear']:.4%}")
            gap.point(lambda v: min(255, v * 8)).save(ones[-1].folder / f"gap-{view}-{others[-1].mode}.png")
    return views, wrong


def learn(runs, masks):
    masks.mkdir(parents=True, exist_ok=True)
    for view in runs[0].views():
        low, high = bounds([p for run in runs for p in run.shots(view, "o")])
        red, green, blue = ImageChops.subtract(high, low).split()
        moving = ImageChops.lighter(ImageChops.lighter(red, green), blue).point(lambda v: 255 if v > STRONGEST_NOISE else 0)
        still = ImageChops.invert(moving.filter(ImageFilter.MaxFilter(5)))
        still.save(masks / (view + ".png"))
        print(f"{view}：遮住 {still.histogram()[0] / (still.width * still.height):.2%}")


def rates(pairs, names):
    wrong = []
    for (weather, what), (a, b) in sorted(pairs.items()):
        if abs(a - b) > 6 * sqrt(BURST * (a + b)) and abs(a - b) > 0.3 * max(a, b):
            wrong.append(f"環境效果 {weather} {what}：{names[0]} {a}，{names[1]} {b}")
    return wrong


def judge_toggle(run):
    views, wrong = pictures([run], "on", [run], "off", skipped="mobs" if "PROBE meshes with-shaders enabled=false" in run.log else None)
    return views, wrong + rates({key: (v["on"], v["off"]) for key, v in run.effects().items()}, ("開", "關"))


def total_effects(runs):
    totals = Counter()
    for run in runs:
        for key, v in run.effects().items():
            totals[key] += v["on"] + v["off"]
    return totals


def judge_pair(off, absent, masks):
    views, wrong = pictures(off, "o", absent, "o", masks)
    rounds = min(len(off), len(absent))
    ours, theirs = total_effects(off[:rounds]), total_effects(absent[:rounds])
    return views, wrong + rates({key: (ours[key], theirs[key]) for key in ours | theirs}, ("全部關閉", "未安裝"))


def subject(problem):
    return re.split(r" 有 |：", problem)[0]


class Trial:
    def __init__(self, bench, name, slug, jars):
        self.bench, self.name, self.jars = bench, name, jars
        self.runs = {}
        self.result = dict(slug=slug, jar=bench.key, versions={f: v for _, f, v in jars.values()}, problems={}, views={})

    def play(self, mode):
        run = self.bench.play(self.name, mode, self.jars)
        self.runs.setdefault(mode, []).append(run)
        return run

    def record(self, name, judged):
        self.result["views"][name], self.result["problems"][name] = judged
        return not judged[1]

    @staticmethod
    def judged(run, judge, *subjects):
        views, wrong = judge(*subjects) if run.done else ({}, [])
        return views, run.problems() + wrong

    def complete(self):
        while missing := self.play("on").missing():
            before = len(self.jars)
            with launching:
                self.jars |= {project: jar for mod in missing for project, jar in supplied(mod).items()}
            if len(self.jars) == before:
                break
        self.result["versions"] = {f: v for _, f, v in self.jars.values()}
        return self.runs["on"][-1]

    def toggle(self, mode):
        earlier = None
        for attempt in range(2):
            run = self.complete() if mode == "on" and not attempt else self.play(mode)
            views, wrong = self.judged(run, judge_toggle, run)
            again = wrong if earlier is None else [p for p in wrong if subject(p) in map(subject, earlier)]
            if once := {*(earlier or []), *wrong} if len(again) < len(wrong) or earlier and not wrong else set():
                self.result.setdefault("once", {})[mode] = sorted(once)
            if self.record(mode, (views, again)) or run.quarrelling():
                return
            earlier = wrong

    def pair(self):
        for _ in range(ROUNDS):
            off, absent = self.play("off"), self.play("absent")
            finished = [pair for pair in zip(self.runs["off"], self.runs["absent"]) if all(run.done for run in pair)]
            if self.record("off", self.judged(off, judge_pair, *map(list, zip(*finished)), self.bench.masks)
                           if absent.done else ({}, ["未安裝時沒有完成，無法比較"])):
                return

    def probe(self):
        self.toggle("on")
        yields = self.runs["on"][-1].yields()
        return {mod for area in PICTURED_AREAS & yields.keys() for mod in yields[area]}

    def finish(self):
        result = self.result
        if "toggle" in self.bench.args.modes:
            if "on" not in self.runs:
                self.toggle("on")
            run = self.runs["on"][-1]
            result |= dict(features=run.features(), yields=run.yields(), meshes=run.meshes(), guests=run.guests())
            if PICTURED_AREAS & result["yields"].keys():
                self.toggle("forced")
        if "pair" in self.bench.args.modes or "hooked" in self.bench.args.modes and result.get("yields"):
            self.pair()
        elif any(result["problems"].values()):
            self.play("absent")
        if absent := self.runs.get("absent"):
            alone, result["absent"] = self.judged(absent[-1], judge_toggle, absent[-1])
            result["restless"] = sorted(view for view, own in alone.items() if excessive(own))
            truth = absent[-1].facts()
            for mode, runs in self.runs.items():
                if absent[-1].done and runs[-1].done:
                    result["problems"].setdefault(mode, []).extend(f"{name} 與未安裝時不同" for name, value in runs[-1].facts().items() if truth.get(name) != value)
            excused = {mode: {f"畫面 {view} " for view in result["restless"] if view in views and views[view]["clear"] <= 2 * alone[view]["clear"]}
                       for mode, views in result["views"].items()}
            result["problems"] = {mode: [p for p in wrong if p not in result["absent"] and not p.startswith(tuple(excused.get(mode, ())))]
                                  for mode, wrong in result["problems"].items()}
        result["runs"] = {mode: [run.folder.name for run in runs] for mode, runs in self.runs.items()}
        result["status"] = status(result)
        if result["status"] in PASSED and not self.bench.args.keep:
            for run in sum(self.runs.values(), []):
                shutil.rmtree(run.folder / "screenshots", ignore_errors=True)
        return result


def status(result):
    absent = result.get("absent") or []
    if any("沒有完成" in p or MIXIN_TROUBLE.search(p) for p in absent):
        return "broken"
    if any(wrong for mode, wrong in result["problems"].items() if mode != "forced"):
        return "unstable" if absent else "fail"
    if not result.get("yields"):
        return "pass"
    if not PICTURED_AREAS & result["yields"].keys():
        return "aside"
    return "aside" if "forced" not in result["problems"] or result["problems"]["forced"] else "cautious"


def wrong(result):
    return result is None or result["status"] in ("fail", "unstable") or result["status"] == "untested" and not result.get("unavailable")


def save(name, result):
    folder = HOME / "results"
    folder.mkdir(parents=True, exist_ok=True)
    (folder / (name + ".json")).write_text(json.dumps(result, ensure_ascii=False, indent=1), "utf-8")


def survey(pages):
    listed = conflicts.projects("all", pages, MAX_AGE)
    findings = next(r for r in json.loads(SURVEYED.read_bytes())["results"] if r["version"] == GAME)["findings"]
    levels = {}
    for f in findings:
        for slug in f["projects"]:
            levels[slug] = max(levels.get(slug, 0), RISK[f["level"]] + (f["feature"] in PICTURED))
    available = [p["slug"] for p in listed if GAME in p["versions"]]
    seen = {p["slug"]: bool(VISIBLE & set(p["categories"])) for p in listed}
    return sorted(available, key=lambda s: (-levels.get(s, 0), not seen[s])), [p["slug"] for p in listed if p["slug"] not in available]


def main():
    cli = argparse.ArgumentParser()
    cli.add_argument("mods", nargs="*", help="Modrinth slugs, or @file with one per line")
    cli.add_argument("--survey", type=int, metavar="PAGES", help="the most downloaded client mods, riskiest first")
    cli.add_argument("--limit", type=int)
    cli.add_argument("--group", type=int, default=1, metavar="MODS", help="test this many mods in one game, split them when something is wrong")
    cli.add_argument("--modes", nargs="+", choices=["toggle", "pair", "hooked"], default=["toggle", "pair"],
                     help="hooked: pair only when a feature stands aside")
    cli.add_argument("--learn", type=int, metavar="RUNS", help="first find the pixels that differ between runs without Free Frames")
    cli.add_argument("--jar", type=Path, default=CANDIDATE)
    cli.add_argument("--jobs", type=int, default=4, choices=range(1, MOST_GAMES + 1))
    cli.add_argument("--extra", nargs="*", default=[], help="mods installed in every run")
    cli.add_argument("--sodium", action="store_true")
    cli.add_argument("--player", action="store_true", help="add the mods and settings of the player's profile")
    cli.add_argument("--shader", metavar="SLUG", help="use this shader pack, needs iris")
    cli.add_argument("--backend", default="vulkan", choices=["vulkan", "opengl"])
    cli.add_argument("--label", default="")
    cli.add_argument("--keep", action="store_true")
    cli.add_argument("--again", action="store_true")
    args = cli.parse_args()
    slugs = [slug for m in args.mods for slug in (Path(m[1:]).read_text("utf-8").split() if m.startswith("@") else [m])]
    if args.survey:
        ranked, unavailable = survey(args.survey)
        slugs += ranked
        print(f"{len(ranked)} 個模組，{len(unavailable)} 個沒有 {GAME} 版本：{' '.join(unavailable)}", flush=True)
    bench = Bench(args)
    label = args.label or "-".join(filter(None, ["sodium" * args.sodium, "player" * args.player, args.shader, args.backend.replace("vulkan", "")]))
    label = "@" + label if label else ""

    def known(slug):
        file = HOME / "results" / (slug + label + ".json")
        result = json.loads(file.read_bytes()) if file.is_file() else {}
        return result if result.get("jar") == bench.key else None

    def note(slug, result, began):
        save(slug + label, result)
        print(f"{result['status']:9} {slug}{label} {time.time() - began:.0f}s", *(f"\n    {p}" for g in result["problems"].values() for p in g[:4]), flush=True)

    def single(slug):
        began = time.time()
        try:
            with launching:
                jars = resolve([*bench.always, *([] if slug.startswith("none") else [slug])])
            result = Trial(bench, slug + label, slug, jars).finish()
        except (LookupError, OSError, ValueError, subprocess.CalledProcessError) as failure:
            result = dict(slug=slug, jar=bench.key, status="untested", unavailable=type(failure) is LookupError, problems={"tool": [repr(failure)]})
        note(slug, result, began)

    def together(slugs):
        if len(slugs) == 1:
            return single(slugs[0])
        began, sets = time.time(), {}
        for slug in slugs:
            try:
                with launching:
                    sets[slug] = resolve([*bench.always, slug])
            except (LookupError, OSError, ValueError, subprocess.CalledProcessError) as failure:
                note(slug, dict(slug=slug, jar=bench.key, status="untested", unavailable=type(failure) is LookupError, problems={"tool": [repr(failure)]}), began)
        if len(sets) < 2:
            return [single(slug) for slug in sets]
        members = list(sets)
        trial = Trial(bench, "group-" + members[0], "+".join(members), {k: v for jars in sets.values() for k, v in jars.items()})
        ids = {s: set().union(*(mod_ids(path) for path, _, _ in jars.values())) for s, jars in sets.items()}
        yielding = trial.probe() | trial.runs["on"][-1].quarrelling()
        apart = [s for s in members if yielding & ids[s]]
        if yielding:
            print("單獨測：", " ".join(sorted(yielding)), "->", " ".join(apart), flush=True)
            for slug in apart or members:
                single(slug)
            rest = [s for s in members if apart and s not in apart]
            return together(rest) if rest else None
        try:
            result = trial.finish()
        except (OSError, ValueError) as failure:
            result = dict(status="untested", problems={"tool": [repr(failure)]})
        if result["status"] not in PASSED:
            print("拆開：", result["status"], " ".join(members), *(f"\n    {p}" for g in result["problems"].values() for p in g[:3]), flush=True)
            half = len(members) // 2
            together(members[:half])
            return together(members[half:])
        for slug in members:
            yields = {area: own for area, mods in result["yields"].items() if (own := sorted(ids[slug] & set(mods)))}
            note(slug, dict(result, slug=slug, group=members, yields=yields, status="aside" if yields else "pass"), began)

    asked = slugs[:args.limit]
    slugs = [slug for slug in asked if args.again or wrong(known(slug))]
    if slugs and args.learn:
        with ThreadPoolExecutor(args.jobs) as pool:
            learn(list(pool.map(lambda _: bench.play("none", "absent", resolve(bench.always)), range(args.learn))), bench.masks)
    groups = [slugs[i:i + args.group] for i in range(0, len(slugs), args.group)]
    with ThreadPoolExecutor(args.jobs) as pool:
        list(pool.map(together, groups))
    return any(wrong(known(slug)) for slug in asked)


if __name__ == "__main__":
    sys.exit(main())
