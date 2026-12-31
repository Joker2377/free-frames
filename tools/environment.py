from __future__ import annotations

import hashlib
import json
import os
import platform
import shutil
import subprocess
import tempfile
import zipfile
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
from urllib.parse import urlsplit

ROOT = Path(__file__).resolve().parents[1]
WORK, BUILD, DIST = ROOT / ".work", ROOT / "build", ROOT / "dist"
LOCK = json.loads((ROOT / "tools/inputs.json").read_bytes())
VERSIONS = tuple(LOCK["games"])
APPDATA = Path(os.environ.get("APPDATA", Path.home() / ".local/share"))
META = Path(os.environ.get("MODRINTH_META", APPDATA / "ModrinthApp/meta"))
OWN_MODS = ("freeframes", "loadweave", "noloadingscreen")
PROFILE_FILE = WORK / "profile.txt"
PLAYER_PROFILE = Path(os.environ.get("FREEFRAMES_PROFILE") or (PROFILE_FILE.read_text(encoding="utf8").strip() if PROFILE_FILE.is_file() else META.parent / "profiles/Free Frames"))
OS = {"Windows": "windows", "Darwin": "osx", "Linux": "linux"}[platform.system()]
MAVEN = "https://maven.fabricmc.net/"
ALLOWED = {"maven.fabricmc.net", "maven.terraformersmc.com", "piston-data.mojang.com",
           "piston-meta.mojang.com", "resources.download.minecraft.net", "repo1.maven.org", "libraries.minecraft.net", "cdn.modrinth.com"}
WORK.mkdir(exist_ok=True)


def jdk():
    candidates = [Path(os.environ[key]) for key in ("JAVA25_HOME", "JAVA_HOME") if key in os.environ]
    candidates.extend(sorted((Path.home()/".gradle/jdks").glob("*25*")))
    if found := shutil.which("javac"):
        candidates.append(Path(found).resolve().parents[1])
    for home in candidates:
        release = home / "release"
        if release.is_file() and 'JAVA_VERSION="25' in release.read_text() and (home / "bin" / ("javac.exe" if OS == "windows" else "javac")).is_file():
            return home / "bin"
    raise RuntimeError("JDK 25 not found. Set JAVA25_HOME to its folder.")


def sha(path, alg="sha256"):
    with path.open("rb") as f:
        return hashlib.file_digest(f, alg).hexdigest()


def fetch(path, url, expected, cached=()):
    alg = {40: "sha1", 64: "sha256", 128: "sha512"}[len(expected)]
    for item in [path, *cached]:
        if item.is_file() and sha(item, alg) == expected:
            return item
    if OS == "windows" and os.name == "nt":
        curl = "curl.exe"
    else:
        curl = "curl"
    parsed = urlsplit(url)
    if parsed.scheme != "https" or parsed.hostname not in ALLOWED:
        raise ValueError("Unexpected download address " + url)
    if os.environ.get("FREEFRAMES_OFFLINE") == "1":
        raise FileNotFoundError(f"Not in the offline cache: {path.name}")
    path.parent.mkdir(parents=True, exist_ok=True)
    temp = path.with_suffix(path.suffix + ".part")
    if parsed.hostname != "resources.download.minecraft.net":
        print("Downloading", path.name, flush=True)
    subprocess.run([curl, "-fsSL", "--proto", "=https", "--retry", "2", "--max-time", "180",
                    "-A", "mod-build/1", url, "-o", str(temp)], check=True)
    if sha(temp, alg) != expected:
        raise ValueError(f"Wrong checksum, not using {path.name}")
    temp.replace(path)
    return path


def artifact(version, project):
    info, = [x for x in LOCK["artifacts"].values() if project == x["project"] and version in x["versions"]]
    name = info["filename"]
    local = (META.parent / "profiles").glob("*/mods/" + name) if project in ("fabric-api", "modmenu") else ()
    return fetch(WORK / "mods" / name, info["url"], info["sha512"], local)


def oldest_fabric_api(version):
    info, = [x for x in LOCK["artifacts"].values() if x["project"] == "oldest-fabric-api" and version in x["versions"]]
    return info["filename"].removeprefix("fabric-api-").split("+")[0]


def assets(game):
    index = game.meta["assetIndex"]
    if (META / "assets/indexes" / (index["id"] + ".json")).is_file():
        return META / "assets"
    folder = WORK / "assets"
    listed = json.loads(fetch(folder / "indexes" / (index["id"] + ".json"), index["url"], index["sha1"]).read_bytes())["objects"]
    hashes = {entry["hash"] for name, entry in listed.items() if not name.endswith(".ogg")}
    with ThreadPoolExecutor(16) as pool:
        for _ in pool.map(lambda h: fetch(folder / "objects" / h[:2] / h, f"https://resources.download.minecraft.net/{h[:2]}/{h}", h), hashes):
            pass
    return folder


def maven_path(coordinate):
    group, name, version = coordinate.split(":")
    return f"{group.replace('.', '/')}/{name}/{version}/{name}-{version}.jar"


def allowed(rules):
    enabled = not rules
    for rule in rules or ():
        rule_os = rule.get("os", {})
        if rule_os.get("name", OS) != OS:
            continue
        if "arch" in rule_os and rule_os["arch"] != platform.machine().lower():
            continue
        enabled = rule["action"] == "allow"
    return enabled


class Game:
    def __init__(self, v, loader=None):
        self.version = v
        lock = LOCK["games"][v]
        self.loader = l = loader or lock["loader"]
        self.dir = BUILD / v
        self.dir.mkdir(parents=True, exist_ok=True)
        self.meta = json.loads(fetch(WORK / (v + ".json"), lock["url"], lock["sha1"]).read_bytes())
        game = self.meta["downloads"]["client"]
        cached = (META / "versions").glob(v + "*/" + v + "*.jar")
        self.jar = fetch(WORK / (v + ".jar"), game["url"], game["sha1"], cached)
        self.libs = []
        for lib in self.meta["libraries"]:
            if not allowed(lib.get("rules")):
                continue
            data = lib["downloads"]["artifact"]
            path = data["path"]
            self.libs.append(fetch(WORK / "libs" / path, data["url"], data["sha1"], [META / "libraries" / path]))
        fabric = LOCK["loader"][l]
        jarpath = maven_path("net.fabricmc:fabric-loader:" + l)
        self.fabric = fetch(WORK / "libs" / jarpath, MAVEN + jarpath, fabric["jar"], [META / "libraries" / jarpath])
        library_json = fetch(WORK / ("loader-" + l + ".json"), MAVEN + jarpath[:-4] + ".json", fabric["json"])
        libs = json.loads(library_json.read_bytes())["libraries"]
        for lib in libs["common"] + libs["client"]:
            path = maven_path(lib["name"])
            self.libs.append(fetch(WORK / "libs" / path, lib["url"] + path, lib["sha256"], [META / "libraries" / path]))
        with zipfile.ZipFile(self.fabric) as z:
            entry, = [n for n in z.namelist() if n.startswith("META-INF/jars/mixinextras-") and n.endswith(".jar")]
            self.extras = self.dir / Path(entry).name
            self.extras.write_bytes(z.read(entry))
        self.cp = [self.fabric, *self.libs, self.jar]
        self.compile_cp = [*self.cp, self.extras, artifact(v, "modmenu"), artifact(v, "sodium")]

    def fabric_modules(self, *extra):
        modules = []
        with zipfile.ZipFile(artifact(self.version, "fabric-api")) as api:
            for module in ("fabric-api-base", "fabric-command-api-v2", "fabric-resource-loader-v1", *extra):
                name, = [s for s in api.namelist() if s.startswith(f"META-INF/jars/{module}-") and s.endswith(".jar")]
                path = self.dir / Path(name).name
                content = api.read(name)
                if not path.is_file() or path.read_bytes() != content:
                    path.write_bytes(content)
                modules.append(path)
        return modules

    def javac(self, name, sources, extra=()):
        dest = Path(tempfile.mkdtemp(dir=self.dir, prefix=name + "-"))
        cp = os.pathsep.join(map(str, [*self.compile_cp, *extra]))
        args = ["--release", "25", "-encoding", "UTF-8", "-proc:none", "-g:source,lines", "-classpath", cp,
                "-d", str(dest), *sorted(map(str, sources))]
        argfile = self.dir / (name + ".args")
        write_args(argfile, args)
        subprocess.run([str(jdk() / "javac"), "-J-Dfile.encoding=UTF-8", "@" + str(argfile)], cwd=ROOT, check=True)
        return dest


def write_args(file, args):
    file.write_text("\n".join('"' + str(a).replace("\\", "\\\\").replace('"', '\\"') + '"' for a in args) + "\n", encoding="utf-8")


def layer_sources(*roots):
    out = {}
    for root in roots:
        for f in sorted(root.rglob("*.java")):
            out[f.relative_to(root).as_posix()] = f
    return out
