import argparse
import contextlib
import functools
import hashlib
import json
import os
import platform
import re
import statistics
import subprocess
import sys
import threading
import time
import zipfile
from concurrent.futures import ThreadPoolExecutor
from dataclasses import dataclass, field

from build import VERSION, filename
from environment import BUILD, DIST, ROOT, VERSIONS

GATE = BUILD / "gate" / VERSION
RESULTS = GATE / "results.json"
REPORT = ROOT / "docs/releases" / f"{VERSION}.md"
LOCK = ROOT / ".work/perf/LOCK"
RUNS = ROOT / ".work/pacing/runs"
LANES = 5
HIDE_FPS = "+cfg:sodium-extra-options.json~extra_settings/show_fps~false"
SPEED_ROUNDS = 3
MORE_SPEED_ROUNDS = 6
NOTICED = {"avg": 3, "low1": 15}
REFUSED = {"avg": 10, "low1": 15}
FASTEST = "12"
NEW_FEATURES = VERSION.endswith(".0")
REVIEWED_SINCE = (0, 5, 0)
MEMORY_ROUNDS = 24
STAGES = ("static", "games", "speed", "manual")
BESIDE = ("sodium-fabric-0.9.2-beta.1+mc26.2.jar", "ImmediatelyFast-Fabric-1.16.4+26.2.jar", "modernfix-5.27.19-build.1.jar", "entityculling-fabric-1.10.5-mc26.2.jar")
CHECK_TOOLS = ("build.py", "check.py", "compat.json", "environment.py", "inputs.json", "packs.py", "suite.py")
TITLES = {"static": "建置與靜態檢查", "games": "遊戲內檢查與畫面比對", "speed": "效能", "manual": "人工確認"}


@dataclass
class Step:
    name: str
    stage: str
    commands: list = field(default_factory=list)
    kind: str = "exit"
    env: dict = field(default_factory=dict)
    goal: str = "結束碼 0"
    excusable: bool = False
    alone: bool = False
    game: str = ""


def tool(name, *args):
    return [sys.executable, "-X", "utf8", str(ROOT / "tools" / name), *map(str, args)]


def previous_release():
    tags = subprocess.run(["git", "tag", "--list", "v*", "--sort=-v:refname"], cwd=ROOT, capture_output=True, text=True).stdout.split()
    return next((tag[1:] for tag in tags if tag != f"v{VERSION}"), None)


def previous_jar(version):
    names = [f"{brand}-{version}-Fabric-26.2.jar" for brand in ("FreeFrames", "LoadWeave")]
    return next((path for name in names for path in (DIST / name, DIST / "old" / name) if path.is_file()), None)


def steps():
    jar = f"-freeframes,{DIST / filename('26.2')}"
    pictures = {
        "geared": "+D:-Dprobe.scene=geared,+D:-Dprobe.ages=60",
        "vanilla-pack": "+D:-Dprobe.scene=geared,+nopacks",
        "states": "+D:-Dprobe.scene=states,+D:-Dprobe.ages=60",
        "downloaded": "+D:-Dprobe.scene=downloaded",
        "mobs": "+D:-Dprobe.scene=mobs,+D:-Dprobe.ages=140",
        "opengl": '+D:-Dprobe.scene=geared,+opt:preferredGraphicsBackend~"opengl"',
        "nopolydium": "+D:-Dprobe.scene=mobs,+D:-Dprobe.ages=140,-polydium",
    }
    players = {
        "switch": "+D:-Dprobe.switch=true,+D:-Dprobe.ambient=true",
        "opengl": '+D:-Dprobe.fight=true,+opt:preferredGraphicsBackend~"opengl"',
        "nopolydium": "+D:-Dprobe.fight=true,-polydium",
    }
    yield Step("build", "static", [tool("build.py")])
    yield Step("unit", "static", [tool("unit.py")])
    yield Step("audit", "static", [tool("check.py", "audit")])
    yield Step("paths", "static", [tool("check.py", "paths")])
    yield Step("paths-beside", "static", [tool("check.py", "paths", "26.2", "--beside", mod) for mod in BESIDE], goal="和常見模組一起裝時，網格仍逐點等於原版")
    yield Step("clean", "static", [tool("release.py", "check")])
    yield Step("notes", "static", [tool("release.py", "notes")], goal="發佈說明有必要的段落與測試過的版本")
    yield Step("conflicts", "static", [tool("conflicts.py")], env={"FREEFRAMES_OFFLINE": "0"})
    yield Step("conflicts-all", "static", [tool("conflicts.py", "--category", "all")], env={"FREEFRAMES_OFFLINE": "0"})
    for version in VERSIONS:
        for section in ("core", "compat"):
            yield Step(f"{section}-{version}", "games", [tool("suite.py", section, "--game", version)], game=version)
        yield Step(f"sodium-menu-{version}", "games", [tool("check.py", "gametest", version, "--sodium")], game=version)
        yield Step(f"oldest-api-{version}", "games", [tool("check.py", "gametest", version, "--oldest")], game=version, goal="用宣告的最低 Fabric API 跑完遊戲內測試")
        yield Step(f"old-opengl-{version}", "games", [tool("check.py", "gametest", version, "--old-opengl")], game=version)
    if NEW_FEATURES:
        for version in VERSIONS:
            yield Step(f"memory-{version}", "games", [tool("check.py", "soak", version, "--rounds", MEMORY_ROUNDS)], game=version,
                       goal=f"重載、換維度、進出世界 {MEMORY_ROUNDS} 輪，記憶體、舊世界與畫面複本不累積")
    yield Step("vulkan-26.2", "games", [tool("check.py", "gametest", "26.2", "--backend", "vulkan")], game="26.2")
    yield Step("two-threads", "games", [tool("check.py", "world", "26.2", "--processors", 2)], game="26.2")
    yield Step("player-world", "games", [tool("check.py", "world", "26.2", "--stack", "local")])
    yield Step("player-server", "games", [tool("check.py", "transit", "26.2", "--stack", "local", "--latency", 200)])
    for name, flags in players.items():
        case = f"gate-{name}={jar},+opt:particles~2,+D:-Dprobe.scene=geared,{flags}"
        yield Step(f"player-{name}", "games", [tool("pacing/java_run.py", 1, case)], "probe", goal="測試流程走完，遊戲正常結束")
    for name, flags in pictures.items():
        case = f"picture-{name}={jar},+opt:particles~2,+D:-Dprobe.picture=true,{HIDE_FPS},{flags}"
        yield Step(f"picture-{name}", "games", [tool("pacing/java_run.py", 1, case)], "picture",
                   goal="與原版不同的像素不超過 0.003%，對照組為 0", excusable=True)
    behaviour = ["behaviour.py", "--jar", DIST / filename("26.2"), "--learn", 5]
    yield Step("behaviour", "games", [tool(*behaviour, "none", f"@{ROOT / 'tools/behaviour-mods.txt'}")], alone=True, env={"FREEFRAMES_GATE": "1", "FREEFRAMES_OFFLINE": "0"},
               goal="和常見的衝突模組一起裝時畫面與效果正確，全部關閉時等於沒安裝")
    yield Step("behaviour-styling", "games", [tool(*behaviour[:3], "--group", 5, f"@{ROOT / 'tools/styling-mods.txt'}")], alone=True, env={"FREEFRAMES_GATE": "1", "FREEFRAMES_OFFLINE": "0"},
               goal="和處理資源包、字型、文字與介面的模組一起裝時，資源、圖集、字型、文字、選單與重載監聽器都等於沒安裝")
    yield Step("behaviour-player", "games", [tool(*behaviour, "none", "--player")], alone=True, env={"FREEFRAMES_GATE": "1", "FREEFRAMES_OFFLINE": "0"}, goal="使用者的模組組：同上")
    yield Step("speed", "speed", kind="speed", goal="與上一版相比：平均不低 3%，最低 1% 不低 15%", excusable=True)
    yield Step("speed-fastest", "speed", kind="speed", goal=f"與歷來最快的 {FASTEST} 相比，標準同上", excusable=True)
    yield Step("read-diff", "manual", goal="讀過與上一版的全部差異，沒有未完成的程式、別人的程式或寫死的裝置假設")
    if NEW_FEATURES and tuple(map(int, VERSION.split("."))) >= REVIEWED_SINCE:
        yield Step("review", "manual", goal="沒看過這些改動的子代理審過規則與記憶體洩漏，找到的問題都已處理")
    yield Step("changelog", "manual", goal="更新內容與說明文件已寫好，含已知問題")


def contents():
    digest = hashlib.sha256()
    for version in VERSIONS:
        path = DIST / filename(version)
        if not path.is_file():
            return None
        with zipfile.ZipFile(path) as z:
            for name in sorted(z.namelist()):
                digest.update(name.encode() + b"\0" + hashlib.sha256(z.read(name)).digest())
    return digest.hexdigest()


@functools.cache
def fixtures():
    digest = hashlib.sha256(graphics().encode())
    files = [ROOT / "tools" / name for name in CHECK_TOOLS] + sorted(path for path in (ROOT / "tests").rglob("*") if path.is_file())
    for path in files:
        content = path.read_bytes()
        if path.name == "build.py":
            content = content.replace(f'VERSION = "{VERSION}"'.encode(), b"")
        digest.update(path.relative_to(ROOT).as_posix().encode() + b"\0" + hashlib.sha256(content).digest())
    return digest.hexdigest()


def inputs(step):
    path = DIST / filename(step.game) if step.game else None
    if path is None or not path.is_file():
        return None
    digest = hashlib.sha256((fixtures() + step.name + repr([command[3:] for command in step.commands])).encode())
    with zipfile.ZipFile(path) as z:
        for name in sorted(z.namelist()):
            content = z.read(name)
            if name == "fabric.mod.json":
                content = json.dumps({**json.loads(content), "version": ""}, sort_keys=True).encode()
            digest.update(name.encode() + b"\0" + hashlib.sha256(content).digest())
    return digest.hexdigest()


def commit():
    head = subprocess.run(["git", "rev-parse", "--short", "HEAD"], cwd=ROOT, capture_output=True, text=True).stdout.strip()
    changed = subprocess.run(["git", "status", "--porcelain"], cwd=ROOT, capture_output=True, text=True).stdout.strip()
    return head + ("+" if changed else "")


class Results:
    def __init__(self, fresh=False):
        self.data = json.loads(RESULTS.read_text(encoding="utf8")) if RESULTS.is_file() else {}
        self.guard = threading.Lock()
        self.earlier = {}
        if fresh:
            return
        for path in sorted(GATE.parent.glob("*/results.json")):
            if path == RESULTS:
                continue
            for name, entries in json.loads(path.read_text(encoding="utf8")).items():
                self.earlier.setdefault(name, []).extend({**entry, "from": path.parent.name} for entry in entries if entry.get("inputs"))

    def attempts(self, step):
        jars, same = contents(), inputs(step)
        own = [entry for entry in self.data.get(step.name, []) if entry["jars"] == jars or same and entry.get("inputs") == same]
        return [entry for entry in self.earlier.get(step.name, []) if same and entry["inputs"] == same] + own

    def add(self, step, **entry):
        entry = {"jars": contents(), "inputs": inputs(step), "commit": commit(), "time": time.strftime("%Y-%m-%d %H:%M"), **entry}
        with self.guard:
            self.data.setdefault(step.name, []).append(entry)
            RESULTS.parent.mkdir(parents=True, exist_ok=True)
            temporary = RESULTS.with_suffix(".tmp")
            temporary.write_text(json.dumps(self.data, ensure_ascii=False, indent=1), encoding="utf8")
            temporary.replace(RESULTS)

    def state(self, step):
        entries = self.attempts(step)
        runs = [entry for entry in entries if "ok" in entry]
        failed = next((i for i in reversed(range(len(entries))) if entries[i].get("ok") is False), None)
        explained = any("note" in entry for entry in (entries if failed is None else entries[failed:]))
        if step.stage == "manual":
            return "pass" if explained else "missing"
        if not runs:
            return "missing"
        if runs[-1]["ok"]:
            return "pass" if failed is None or explained else "unexplained"
        return "excused" if step.excusable and explained and not runs[-1].get("refused") else "fail"


def execute(step, command, log):
    env = {**os.environ, "FREEFRAMES_OFFLINE": "1", **step.env}
    with log.open("ab") as out:
        code = subprocess.call(command, cwd=ROOT, stdout=out, stderr=subprocess.STDOUT, env=env)
    return code, log.read_text(encoding="utf8", errors="replace")


def newest_run(text):
    return RUNS / re.findall(r"^== \S+ r0 .* (\S+)$", text, re.M)[-1]


def judge(step, log):
    if step.kind == "speed":
        return speed(log, FASTEST if step.name == "speed-fastest" else previous_release())
    code, text = 0, ""
    for command in step.commands:
        code, text = execute(step, command, log)
        if code:
            return False, "", False
    if step.kind == "exit":
        return True, "", False
    finished = "PROBE done" in text and re.search(r"^== \S+ r0 rc=0 ", text, re.M) and "PROBE meshes failed" not in text
    if step.kind == "probe" or not finished:
        return bool(finished), "", False
    code, text = execute(step, tool("pacing/picture.py", newest_run(text)), log)
    changed = [float(value) for value in re.findall(r"meshes .*?>2: ([\d.]+)%", text)]
    return code == 0, f"最多 {max(changed, default=0):.5f}%", False


def measure(rounds, old, new, log):
    command = tool("pacing/compare.py", rounds, f"old=-freeframes,{old}", f"new=-freeframes,{new}")
    code, text = execute(Step("speed", "speed"), command, log)
    rows = {name: (float(avg), float(low1)) for name, avg, low1 in
            re.findall(rf"^(old|new)\s+{rounds}\s+([\d.]+)\s+([\d.]+)", text, re.M)}
    if code or len(rows) != 2:
        return None
    return {key: (rows["old"][i], rows["new"][i], 100 * (1 - rows["new"][i] / rows["old"][i])) for i, key in enumerate(("avg", "low1"))}


def speed(log, version):
    old = previous_jar(version)
    if old is None:
        return False, f"找不到 {version} 的 JAR", False
    batches = []
    for rounds in (SPEED_ROUNDS, MORE_SPEED_ROUNDS):
        batch = measure(rounds, old, DIST / filename("26.2"), log)
        if batch is None:
            return False, "有無效的輪次", False
        batches.append(batch)
        if all(batch[key][2] < NOTICED[key] for key in NOTICED):
            break
    last = batches[-1]
    detail = f"對 {version}：" + "，".join(f"{label} {last[key][0]:.0f} → {last[key][1]:.0f}" for key, label in (("avg", "平均"), ("low1", "最低 1%")))
    clear = all(last[key][2] < NOTICED[key] for key in NOTICED)
    refused = len(batches) == 2 and any(statistics.fmean(batch[key][2] >= REFUSED[key] for batch in batches) == 1 for key in REFUSED)
    return clear, detail, refused


def perform(step, results):
    log = GATE / f"{step.name}.log"
    log.parent.mkdir(parents=True, exist_ok=True)
    log.write_text("", encoding="utf8")
    began = time.monotonic()
    ok, detail, refused = judge(step, log)
    results.add(step, ok=ok, detail=detail, refused=refused, seconds=round(time.monotonic() - began))
    if not ok:
        failures = len(results.attempts(step))
        log.replace(log.with_name(f"{step.name}-failed-{failures}.log"))
    print("OK  " if ok else "FAIL", step.name, detail, flush=True)


@contextlib.contextmanager
def alone():
    LOCK.parent.mkdir(parents=True, exist_ok=True)
    LOCK.write_text(time.strftime("%Y-%m-%d %H:%M"), encoding="utf8")
    try:
        yield
    finally:
        LOCK.unlink(missing_ok=True)


def in_order(steps, results):
    for step in steps:
        perform(step, results)


def run(chosen, results):
    static = [step for step in chosen if step.stage == "static"]
    games = [step for step in chosen if step.stage == "games"]
    in_order(static, results)
    if any(results.state(step) == "fail" for step in static):
        print("前面的檢查沒過，不啟動遊戲。")
        return
    later = [step for step in games if step.alone]
    games = [step for step in games if not step.alone]
    shared = [step for step in games if step.kind != "exit"]
    with ThreadPoolExecutor(LANES) as pool:
        jobs = [pool.submit(in_order, shared, results)] if shared else []
        jobs += [pool.submit(perform, step, results) for step in games if step.kind == "exit"]
        for job in jobs:
            job.result()
    in_order(later, results)
    last = [step for step in chosen if step.stage == "speed"]
    if last:
        with alone():
            in_order(last, results)


def graphics():
    try:
        answer = subprocess.run(["nvidia-smi", "--query-gpu=name,driver_version", "--format=csv,noheader"], capture_output=True, text=True)
        return answer.stdout.strip() or "未知"
    except FileNotFoundError:
        return "未知"


def report(results):
    words = {"pass": "通過", "excused": "例外", "fail": "**沒過**", "missing": "**沒做**", "unexplained": "**原因沒寫**"}
    lines = [f"# Free Frames {VERSION} 發佈報告", "", "由 `tools/gate.py` 產生，不要手動修改。", "",
             f"- 產生時間：{time.strftime('%Y-%m-%d %H:%M')}", f"- 程式：`{commit()}`", f"- JAR 內容：`{contents()}`",
             f"- 對照版本：{previous_release()}", f"- 電腦：{platform.platform()}，{os.cpu_count()} 執行緒，{graphics()}", ""]
    ready = True
    for stage in STAGES:
        lines += [f"## {TITLES[stage]}", "", "| 項目 | 結果 | 標準 | 次數 | 數字與說明 |", "| --- | --- | --- | ---: | --- |"]
        for step in steps():
            if step.stage != stage:
                continue
            entries, state = results.attempts(step), results.state(step)
            ready &= state in ("pass", "excused")
            runs = [entry for entry in entries if "ok" in entry]
            failed = sum(not entry["ok"] for entry in runs)
            count = f"{len(runs)}（{failed} 次沒過）" if failed else str(len(runs) or "—")
            if runs and "from" in runs[-1]:
                count += f"（沿用 {runs[-1]['from']}，{runs[-1]['time']}）"
            texts = ([runs[-1]["detail"]] if runs else []) + [entry["note"] for entry in entries if "note" in entry]
            lines.append(f"| `{step.name}` | {words[state]} | {step.goal} | {count} | {'；'.join(filter(None, texts)).replace('|', '／')} |")
        lines.append("")
    lines += ["## 判定", "", "**可以發佈**" if ready else "**不可發佈**", ""]
    REPORT.parent.mkdir(parents=True, exist_ok=True)
    REPORT.write_text("\n".join(lines), encoding="utf8", newline="\n")
    print(("可以發佈" if ready else "不可發佈") + f"：{REPORT}")
    return ready


def main():
    cli = argparse.ArgumentParser(description="Runs the release rubric and records every attempt for the current JARs.")
    cli.add_argument("names", nargs="*", metavar="STEP", help="repeat these steps; without names, everything that has not passed yet")
    cli.add_argument("--stage", choices=STAGES[:3], action="append")
    cli.add_argument("--list", action="store_true")
    cli.add_argument("--report", action="store_true", help="only write the report")
    cli.add_argument("--fresh", action="store_true", help="do not accept results of earlier versions, even for the same game, tests, JAR and driver")
    cli.add_argument("--note", metavar="TEXT", help="confirm a manual step, explain a failure or accept a documented exception")
    args = cli.parse_args()
    known = {step.name: step for step in steps()}
    if unknown := set(args.names) - known.keys():
        cli.error(f"unknown steps {sorted(unknown)}")
    results = Results(args.fresh)
    if args.list:
        for step in known.values():
            print(f"{results.state(step):12}{step.stage:8}{step.name}")
        return True
    if args.note:
        if len(args.names) != 1:
            cli.error("--note needs exactly one step")
        results.add(known[args.names[0]], note=args.note)
    elif not args.report:
        chosen = [known[name] for name in args.names] or [step for step in known.values() if results.state(step) in ("missing", "fail")]
        run([step for step in chosen if not args.stage or step.stage in args.stage], results)
    return report(results)


if __name__ == "__main__":
    sys.exit(0 if main() else 1)
