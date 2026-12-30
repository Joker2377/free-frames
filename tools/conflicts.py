from __future__ import annotations

import argparse
import fnmatch
import hashlib
import io
import json
import os
import re
import subprocess
import sys
import time
import zipfile
from collections import defaultdict
from concurrent.futures import ProcessPoolExecutor, ThreadPoolExecutor
from pathlib import Path
from urllib.parse import urlencode

from classfile import PRIVATE, STATIC, SYNTHETIC, parse
from environment import BUILD, DIST, LOCK, META, ROOT, VERSIONS, WORK, fetch

API = "https://api.modrinth.com/v2/"
CACHE = WORK / "conflicts"
PER_PAGE = 20
MAX_ENTRY = 256 << 20
CLIENT = ["client_side:required", "client_side:optional"]
KNOWN = json.loads(Path(__file__).with_suffix(".json").read_bytes())
SOURCE = ROOT / "src/main/java/dev/loadweave"
LEVELS = ["low", "job", "medium", "high", "declared"]
READ = {"source": "原始碼", "bytecode": "位元組碼", "hook": "只看掛載位置"}
STATES = {"new": "未審", "pending": "待修改", "reviewed": "已審", "yields": "已讓出"}
TITLES = {"declared": "宣告不相容", "high": "高", "medium": "中", "job": "可能做同一件事"}
HOOKS = {"Overwrite", "Redirect", "Inject", "ModifyVariable", "ModifyArg", "ModifyArgs", "ModifyConstant", "WrapOperation",
         "WrapMethod", "WrapWithCondition", "ModifyExpressionValue", "ModifyReturnValue", "ModifyReceiver"}
MARKERS = {name.split(".")[0].encode() for rules in KNOWN["indirect"].values() for names in rules.values() for name in names}
PLAIN = {"Unique", "Shadow", "Accessor", "Invoker", "Intrinsic"}


def ask(path, max_age, **query):
    url = API + path + "?" + urlencode({k: v if isinstance(v, (str, int)) else json.dumps(v) for k, v in query.items()})
    file = CACHE / "api" / (hashlib.sha256(url.encode()).hexdigest()[:24] + ".json")
    offline = os.environ.get("LOADWEAVE_OFFLINE") == "1"
    if file.is_file() and (offline or time.time() - file.stat().st_mtime < max_age * 3600):
        return json.loads(file.read_bytes())
    if offline:
        raise FileNotFoundError("離線快取缺少 " + path)
    file.parent.mkdir(parents=True, exist_ok=True)
    time.sleep(0.25)
    answer = subprocess.run(["curl", "-fsS", "--proto", "=https", "--retry", "4", "--retry-delay", "15", "--max-time", "60",
                             "-A", "mod-build/1", url], check=True, capture_output=True).stdout
    data = json.loads(answer)
    file.write_bytes(answer)
    return data


def projects(category, pages, max_age):
    hits, facets = [], [["project_type:mod"], ["categories:" + category], ["categories:fabric"]]
    if category == "all":
        facets[1:2] = [CLIENT, ["versions:" + v for v in VERSIONS]]
    for page in range(pages):
        hits += ask("search", max_age, facets=facets, index="downloads", limit=PER_PAGE, offset=page * PER_PAGE)["hits"]
    return list({hit["project_id"]: hit for hit in hits}.values())


def newest(project, versions, max_age):
    if not set(versions) & set(project["versions"]):
        return {}
    listed = ask(f"project/{project['project_id']}/version", max_age, loaders=["fabric"], game_versions=list(VERSIONS), include_changelog="false")
    chosen = {}
    for v in versions:
        fits = [x for x in listed if v in x["game_versions"] and x["files"]]
        if fits:
            best = max(fits, key=lambda x: (x["version_type"] == "release", x["date_published"]))
            chosen[v] = best, next((f for f in best["files"] if f["primary"]), best["files"][0])
    return chosen


def download(file):
    path = CACHE / "jars" / (file["hashes"]["sha512"][:32] + ".jar")
    try:
        return fetch(path, file["url"], file["hashes"]["sha512"]), None
    except (OSError, ValueError, subprocess.CalledProcessError) as failure:
        return None, str(failure)


def many(value):
    return value if isinstance(value, list) else [] if value is None else [value]


def selector(text):
    text = re.sub(r"\s", "", text)
    if text.startswith("/") or "name=" in text:
        return text, None
    head, bracket, tail = text.partition("(")
    name = re.sub(r"([*+]|\{[\d,]+\})$", "", re.split(r"[;.]", head.split(":")[0])[-1]) or "*"
    return name, bracket + tail if bracket else None


def points(annotation):
    out = []
    for at in many(annotation.get("at")):
        target = re.sub(r"\s", "", at.get("target", "")).split("(")[0].split(":")[0]
        match = re.fullmatch(r"L?([\w/$.]+?)[;.](<?[\w$]+>?)", target)
        out.append([at.get("value", ""), match[1].replace(".", "/") if match else "", match[2] if match else target])
    if annotation["@"].endswith("/ModifyConstant"):
        out.append(["CONSTANT", "", json.dumps(annotation.get("constant"), sort_keys=True, default=str)])
    return out


def mixin(node, default_priority):
    found = next((a for a in node["annotations"] if a["@"].endswith("/asm/mixin/Mixin")), None)
    if not found:
        return None
    targets = [t[1:-1] if t.startswith("L") and t.endswith(";") else t.replace(".", "/") for t in many(found.get("value")) + many(found.get("targets"))]
    hooks = []
    for method in node["methods"]:
        names = {a["@"].rsplit("/", 1)[-1]: a for a in method["annotations"]}
        for kind in names.keys() & HOOKS:
            annotation = names[kind]
            methods = [[method["name"], method["desc"]]] if kind == "Overwrite" else [selector(m) for m in many(annotation.get("method"))]
            hooks.append(dict(kind=kind, handler=method["name"], methods=methods, points=points(annotation),
                              cancellable=bool(annotation.get("cancellable"))))
        if not names.keys() & (HOOKS | PLAIN) and not method["access"] & (PRIVATE | STATIC | SYNTHETIC) and "<" not in method["name"]:
            hooks.append(dict(kind="Merge", handler=method["name"], methods=[[method["name"], method["desc"]]], points=[], cancellable=False))
    return dict(name=node["name"], targets=targets, priority=found.get("priority", default_priority), hooks=hooks)


def entry(z, name):
    if z.getinfo(name).file_size > MAX_ENTRY:
        raise ValueError("檔案過大 " + name)
    return z.read(name)


def read_json(z, name):
    text = re.sub(r'("(?:\\.|[^"\\])*")|//[^\n]*|/\*.*?\*/', lambda m: m[1] or "", entry(z, name).decode("utf-8-sig"), flags=re.S)
    return json.loads(text, strict=False)


def uses(z, files, skipped):
    found = []
    for file in files:
        if file.endswith(".class") and file not in skipped and any(marker in (data := entry(z, file)) for marker in MARKERS):
            node = parse(data)
            for feature, rules in KNOWN["indirect"].items():
                hits = {"extends " + node["parent"]} & {"extends " + c for c in rules["extends"]}
                hits |= {used for used in node["uses"] if used in rules["uses"] or used.rsplit(".", 1)[-1] in rules["calls"]}
                found += [[feature, hit, node["name"]] for hit in hits]
    return found


def read_mod(data, name):
    mods, problems = [], []
    with zipfile.ZipFile(io.BytesIO(data) if isinstance(data, bytes) else data) as z:
        files = set(z.namelist())
        if "fabric.mod.json" not in files:
            return [], [name + "：沒有 fabric.mod.json"]
        meta = read_json(z, "fabric.mod.json")
        mod = dict(id=meta["id"], version=str(meta.get("version")), mixins=[], uses=[],
                   **{key: meta.get(key) or {} for key in ("breaks", "conflicts", "depends")}, provides=meta.get("provides") or [])
        for config in meta.get("mixins") or []:
            side = config.get("environment", "*") if isinstance(config, dict) else "*"
            config = config["config"] if isinstance(config, dict) else config
            if side == "server":
                continue
            if config not in files:
                problems.append(f"{meta['id']}：缺少 {config}")
                continue
            listing = read_json(z, config)
            folder = listing.get("package", "").replace(".", "/") + "/"
            listed = {folder + n.replace(".", "/") + ".class" for key in ("mixins", "client") for n in listing.get(key) or []}
            hidden = {f for f in files if listing.get("plugin") and f.startswith(folder) and f.endswith(".class")} \
                - listed - {folder + n.replace(".", "/") + ".class" for n in listing.get("server") or []}
            for file in sorted((listed & files) | hidden):
                try:
                    if found := mixin(parse(entry(z, file)), listing.get("mixinPriority", 1000)):
                        mod["mixins"].append(found | dict(plugin=listing.get("plugin"), listed=file in listed))
                except Exception as failure:
                    problems.append(f"{meta['id']}：無法解析 {file}（{failure!r}）")
        try:
            mod["uses"] = uses(z, sorted(files), {m["name"] + ".class" for m in mod["mixins"]})
        except Exception as failure:
            problems.append(f"{meta['id']}：無法檢查類別的使用（{failure!r}）")
        mods.append(mod)
        for nested in meta.get("jars") or []:
            if nested["file"] in files:
                inner, more = analyse(entry(z, nested["file"]), nested["file"])
                mods += inner
                problems += more
    return mods, problems


def analyse(data, name=None):
    name = name or data.name
    try:
        return read_mod(data, name)
    except Exception as failure:
        return [], [f"{name}：{failure!r}"]


class Vanilla:
    def __init__(self, version):
        meta = json.loads(fetch(WORK / (version + ".json"), LOCK["games"][version]["url"], LOCK["games"][version]["sha1"]).read_bytes())
        client = meta["downloads"]["client"]
        self.zip = zipfile.ZipFile(fetch(WORK / (version + ".jar"), client["url"], client["sha1"], (META / "versions").glob(f"{version}*/{version}*.jar")))
        self.classes = {}

    def methods(self, owner):
        if owner not in self.classes:
            try:
                self.classes[owner] = [(m["name"], m["desc"]) for m in parse(self.zip.read(owner + ".class"))["methods"]]
            except KeyError:
                self.classes[owner] = []
        return self.classes[owner]

    def resolve(self, owner, hook):
        found = set()
        for name, desc in hook["methods"]:
            if name.startswith("/") or "name=" in name:
                body = re.search(r"/(.*?)/", name)
                found |= {m for m in self.methods(owner) if body and re.search(body[1], m[0])}
                continue
            found |= {m for m in self.methods(owner) if fnmatch.fnmatchcase(m[0], name) and desc in (None, m[1])}
        return found or ({tuple(m) for m in hook["methods"]} if hook["kind"] == "Merge" else found)


def own_features():
    text = (SOURCE / "OptimizationPlugin.java").read_text(encoding="utf-8")
    owners = {}
    for names, action in re.findall(r"case ([^>]*?)->([^;]*);", text):
        feature = re.search(r"Feature\.(\w+)", action)
        owners |= {name: feature[1] if feature else "LOADING_PAGES" for name in re.findall(r'"(\w+)"', names)}
    text = (SOURCE / "Compatibility.java").read_text(encoding="utf-8")
    lists = {name: re.findall(r'"([^"]+)"', body) for name, body in re.findall(r"List<String> (\w+) = List\.of\((.*?)\);", text, re.S)}
    yields = {}
    for part in text.split("Map.entry(Feature.")[1:]:
        feature, body = re.match(r"(\w+),(.*?)(?:\)\)\)|\n)", part + "\n", re.S).groups()
        yields[feature] = set(re.findall(r'"([^"]+)"', body)).union(*(lists[n] for n in lists if re.search(rf"\b{n}\b", body)))
    if not owners or not yields:
        raise ValueError("無法讀取功能清單")
    return owners, yields


def own_mixins(version):
    jars = DIST.glob(f"LoadWeave-*-Fabric-{version}.jar")
    path = max(jars, key=lambda p: [int(n) for n in p.name.split("-")[1].split(".")])
    mods, problems = read_mod(path, path.name)
    if problems:
        raise ValueError(problems)
    return path, mods[0]


def replaces(hook):
    return hook["cancellable"] or hook["kind"] in ("Overwrite", "Merge", "WrapMethod")


def level(mine, theirs):
    if {"Overwrite", "Merge"} & {mine["kind"], theirs["kind"]} or replaces(mine) and replaces(theirs):
        return "high"
    same = {tuple(p) for p in mine["points"] if p[2]} & {tuple(p) for p in theirs["points"] if p[2]}
    return "high" if same and {mine["kind"], theirs["kind"]} & {"Redirect", "ModifyConstant"} else "medium"


def describe(mix, hook):
    where = ", ".join(sorted({p[2] or p[0] for p in hook["points"]}))
    return f"{hook['kind']}{'（可取消）' if hook['cancellable'] else ''} {mix['name'].rsplit('/', 1)[-1]}.{hook['handler']}" + (f" @ {where}" if where else "")


def short(owner):
    return owner.rsplit("/", 1)[-1]


class Report:
    def __init__(self, own_id, vanilla, own, owners, yields):
        self.own_id, self.vanilla, self.yields = own_id, vanilla, yields
        self.hooks, self.classes, self.features = defaultdict(list), defaultdict(set), set()
        self.found = {}
        for mix in own["mixins"]:
            feature = owners[short(mix["name"])]
            self.features.add(feature)
            for target in mix["targets"]:
                self.classes[target].add(feature)
                for hook in mix["hooks"]:
                    for method in vanilla.resolve(target, hook):
                        self.hooks[target, method].append((feature, mix, hook))
        self.bypassed = defaultdict(dict)
        for feature, group in KNOWN["bypassed"].items():
            for place in group if feature in self.features else ():
                owner, _, method = place.partition(".")
                self.bypassed[owner][method or "*"] = feature

    def add(self, mod, project, rank, feature, place, mine, theirs):
        key = mod["id"], feature, place
        found = self.found.setdefault(key, dict(mod=mod["id"], version=mod["version"], projects=set(), feature=feature, place=place,
                                                level=rank, yields=mod["id"] in self.yields.get(feature, ()), mine=set(), theirs=set()))
        found["level"] = max(found["level"], rank, key=LEVELS.index)
        found["projects"].add(project["slug"])
        found["mine"] |= {mine} - {""}
        found["theirs"] |= {theirs} - {""}

    def compare(self, mods, project):
        ids = {mod["id"] for mod in mods}
        for mod in mods:
            for key in ("breaks", "conflicts"):
                if self.own_id in mod[key]:
                    self.add(mod, project, "declared", "*", key, "", str(mod[key][self.own_id]))
            for mix in mod["mixins"]:
                for target in mix["targets"]:
                    self.compare_class(mod, project, mix, target)
            for feature, what, where in mod["uses"]:
                if feature in self.features:
                    self.add(mod, project, "medium", feature, "間接：" + short(what), "", short(where))
        text = f"{project['title']} {project['description']}"
        for feature, pattern in KNOWN["jobs"].items():
            if feature in self.features and not ids & self.yields.get(feature, set()) and re.search(pattern, text, re.I):
                self.add(mods[0], project, "job", feature, "說明", "", project["description"])

    def compare_class(self, mod, project, mix, target):
        for feature in self.classes.get(target, ()):
            if mix["hooks"]:
                self.add(mod, project, "low", feature, short(target), "", mix["name"].rsplit("/", 1)[-1])
        if not mix["hooks"] and "*" in self.bypassed.get(target, ()):
            self.add(mod, project, "medium", self.bypassed[target]["*"], "間接：" + short(target), "", short(mix["name"]))
        for hook in mix["hooks"]:
            for method in self.vanilla.resolve(target, hook):
                place = f"{short(target)}.{method[0]}"
                for feature, own, mine in self.hooks.get((target, method), ()):
                    self.add(mod, project, level(mine, hook), feature, place, describe(own, mine), describe(mix, hook))
                feature = self.bypassed[target].get(method[0], self.bypassed[target].get("*")) if target in self.bypassed else None
                if feature and method in self.vanilla.methods(target):
                    self.add(mod, project, "medium", feature, place, "略過原版的這個方法", describe(mix, hook))


def review(finding):
    for known in KNOWN["reviewed"]:
        if finding["mod"] in known["mods"] and finding["feature"] in known["features"] and LEVELS.index(known["level"]) >= LEVELS.index(finding["level"]) \
                and any(fnmatch.fnmatchcase(finding["place"], p) for p in known.get("places", ["*"])):
            return known
    return None


def check(version, chosen, analyses, owners, yields):
    path, own = own_mixins(version)
    report, problems = Report(own["id"], Vanilla(version), own, owners, yields), []
    for project, files in chosen:
        if version in files:
            mods, trouble = analyses[files[version][1]["hashes"]["sha512"]]
            problems += [f"{project['slug']}：{t}" for t in trouble]
            if mods:
                report.compare(mods, project)
    findings = sorted(report.found.values(), key=lambda f: (-LEVELS.index(f["level"]), f["mod"], f["feature"], f["place"]))
    for f in findings:
        known = review(f)
        f |= {k: sorted(f[k]) for k in ("projects", "mine", "theirs")}
        f["status"] = "yields" if f["yields"] else "new" if not known else "pending" if known["decision"] == "yield" else "reviewed"
        f |= {k: known and known[k] for k in ("decision", "reason", "read")}
    return dict(version=version, jar=path.name, checked=sum(version in files for _, files in chosen), findings=findings, problems=sorted(set(problems)))


def markdown(results, total, date, category):
    lines = [f"# 相容性靜態檢查（{date}）", "", f"Modrinth 下載數前 {total} 個 Fabric 模組，分類 {category}。", ""]
    for result in results:
        lines += [f"## {result['version']}（{result['jar']}，{result['checked']} 個模組有對應檔案）", "",
                  "| 等級 | 狀態 | 讀法 | 模組 | 功能 | 位置 | 我們 | 對方 |", "| --- | --- | --- | --- | --- | --- | --- | --- |"]
        for f in result["findings"]:
            if f["level"] != "low":
                cells = [TITLES[f["level"]], STATES[f["status"]], READ.get(f["read"], ""), f"{f['mod']} {f['version']}", f["feature"], f["place"], "<br>".join(f["mine"]), "<br>".join(f["theirs"])]
                lines.append("| " + " | ".join(c.replace("|", "\\|").replace("\n", " ") for c in cells) + " |")
        lines += ["", "只有同一個類別：" + "、".join(sorted({f["mod"] for f in result["findings"] if f["level"] == "low"})), ""]
        lines += ["無法檢查：", *("- " + p for p in result["problems"]), ""] if result["problems"] else []
    return "\n".join(lines)


def main():
    cli = argparse.ArgumentParser()
    cli.add_argument("versions", nargs="*", metavar="MC")
    cli.add_argument("--category", default="optimization", help="a Modrinth category, or all")
    cli.add_argument("--pages", type=int, default=20)
    cli.add_argument("--max-age", type=float, default=24, metavar="HOURS", help="reuse answers of the API up to this age")
    args = cli.parse_args()
    versions = args.versions or list(VERSIONS)
    if unknown := set(versions) - set(VERSIONS):
        cli.error("沒有這個版本 " + ", ".join(sorted(unknown)))
    owners, yields = own_features()
    listed = projects(args.category, args.pages, args.max_age)
    chosen = [(project, newest(project, versions, args.max_age)) for project in listed]
    files = {file["hashes"]["sha512"]: file for _, found in chosen for _, file in found.values()}
    print(f"{len(listed)} 個專案，{sum(bool(found) for _, found in chosen)} 個支援這些版本，{len(files)} 個檔案", flush=True)
    with ThreadPoolExecutor(6) as pool:
        paths = dict(zip(files, pool.map(download, files.values())))
    analyses = {key: ([], [problem]) for key, (path, problem) in paths.items() if not path}
    ready = {key: path for key, (path, _) in paths.items() if path}
    with ProcessPoolExecutor() as pool:
        analyses |= zip(ready, pool.map(analyse, ready.values(), chunksize=4))
    results = [check(v, chosen, analyses, owners, yields) for v in versions]
    output = BUILD / "checks"
    name = "conflicts" if args.category == "optimization" else "conflicts-" + args.category
    output.mkdir(parents=True, exist_ok=True)
    date = time.strftime("%Y-%m-%d")
    (output / (name + ".json")).write_text(json.dumps(dict(date=date, category=args.category, projects=len(listed), results=results), ensure_ascii=False, indent=1), encoding="utf-8")
    (output / (name + ".md")).write_text(markdown(results, len(listed), date, args.category), encoding="utf-8")
    failed = False
    for result in results:
        counts = defaultdict(int)
        for f in result["findings"]:
            counts[f["level"], f["status"]] += 1
        print(f"{result['version']}：{result['checked']} 個模組，無法檢查 {len(result['problems'])}")
        for rank in reversed(LEVELS[1:]):
            print(f"  {TITLES[rank]}：" + "，".join(f"{title} {counts[rank, state]}" for state, title in STATES.items()))
        for f in result["findings"]:
            if f["level"] != "low" and f["status"] in ("new", "pending"):
                failed |= f["status"] == "pending" or f["level"] in ("declared", "high")
                print("   ", STATES[f["status"]], TITLES[f["level"]], f["mod"], f["feature"], f["place"], sep="  ")
    print("詳細結果", output / (name + ".md"))
    return 1 if failed else 0


if __name__ == "__main__":
    sys.exit(main())
