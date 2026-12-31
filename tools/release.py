import json
import re
import subprocess
import sys
import zipfile
from pathlib import Path

from build import VERSION, checksums, filename, verify
from environment import BUILD, DIST, LOCK, PLAYER_PROFILE, ROOT, VERSIONS, WORK, artifact, sha

HEADINGS = ("Added", "Changed", "Fixed", "Removed", "Known issues", "Upgrading")
COMPANIONS = {"sodium": "Sodium", "polydium": "Polydium", "ixeris": "Ixeris", "entityculling": "Entity Culling", "immediatelyfast": "ImmediatelyFast",
              "lithium": "Lithium", "modernfix": "ModernFix", "sodium-extra": "Sodium Extra", "modmenu": "Mod Menu"}
LOCAL_ONLY = ("docs", "AGENTS.md", "CLAUDE.md")
COMMENT = re.compile(r"^\s*(//|/\*|\*)|[;{})]\s*(//|/\*)")
SECRET = r"gh[pousr]_[A-Za-z0-9]{20}|github_pat_[A-Za-z0-9]|mr[pa]_[A-Za-z0-9]{20}|BEGIN [A-Z ]*PRIVATE KEY"


def git(*args, allowed=(0,)):
    result = subprocess.run(["git", *args], cwd=ROOT, capture_output=True, text=True, encoding="utf-8")
    if result.returncode not in allowed:
        sys.exit(result.stderr.strip())
    return result.stdout.splitlines()


def published_local_files():
    return git("log", "--format=%h %s", "HEAD", "--", *LOCAL_ONLY)


def comments():
    return [f"{path.relative_to(ROOT).as_posix()}:{number}" for path in sorted((ROOT / "src").rglob("*.java"))
            for number, line in enumerate(path.read_text(encoding="utf-8").splitlines(), 1) if COMMENT.search(line)]


def personal_data():
    names = [Path.home().name, *git("config", "user.email", allowed=(0, 1))]
    patterns = [part for name in names if name for part in ("-e", name)]
    return git("grep", "-nIiF", *patterns, allowed=(0, 1)) + git("grep", "-nIE", SECRET, allowed=(0, 1))


def broken_jars():
    problems = []
    for version in VERSIONS:
        try:
            verify(DIST / filename(version), version)
        except (OSError, KeyError, ValueError, zipfile.BadZipFile) as error:
            problems.append(f"{filename(version)}: {error}")
    return problems


def check():
    tag = f"v{VERSION}"
    results = {
        f"{tag} is not on GitHub yet": git("ls-remote", "--tags", "origin", f"refs/tags/{tag}"),
        "everything is committed": git("status", "--porcelain"),
        "docs were never committed": published_local_files(),
        "no comments in src": comments(),
        "no personal data or secrets": personal_data(),
        "four valid JARs": broken_jars(),
    }
    for name, problems in results.items():
        print("FAIL" if problems else "OK  ", name)
        for problem in problems[:10]:
            print("    ", problem)
    return not any(results.values())


def contents(path):
    with zipfile.ZipFile(path) as z:
        return {name: z.read(name) for name in z.namelist()}


def compare(folder):
    sums = folder / "SHA256SUMS.txt"
    listed = dict(reversed(line.split()) for line in sums.read_text(encoding="ascii").splitlines()) if sums.is_file() else None
    passed = True
    for version in VERSIONS:
        name = filename(version)
        found = next(folder.rglob(name), None)
        ok = bool(found) and contents(found) == contents(DIST / name) and (listed is None or listed.get(name) == sha(found))
        print("OK  " if ok else "FAIL", name if found else name + " is missing")
        passed &= ok
    return passed


def installed(version):
    compat = json.loads((ROOT / "tools/compat.json").read_bytes())["groups"][version]
    names = {name for group in compat.values() for name in group}
    jars = [WORK / "compat" / name for name in names]
    jars += [artifact(version, project) for project in ("fabric-api", "modmenu", "sodium")]
    if version == "26.2":
        jars += sorted((PLAYER_PROFILE / "mods").glob("*.jar"))
    found = {}
    for path in jars:
        if path.is_file():
            with zipfile.ZipFile(path) as z:
                if "fabric.mod.json" in z.namelist():
                    meta = json.loads(z.read("fabric.mod.json"), strict=False)
                    found.setdefault(meta["id"], set()).add(re.split(r"[+-](?:mc|fabric|build|26)", meta["version"])[0])
    return found


def order(text):
    return [int(part) for part in re.findall(r"\d+", text)]


def notes():
    text = (ROOT / "docs/changelog.md").read_text(encoding="utf8")
    section = re.search(rf"^## {re.escape(VERSION)}\n(.*?)(?=^## |\Z)", text, re.M | re.S)
    if not section:
        sys.exit(f"docs/changelog.md has no section for {VERSION}")
    body = section[1].strip()
    headings = re.findall(r"^### (.+)$", body, re.M)
    if "Known issues" not in headings or set(headings) - set(HEADINGS):
        sys.exit(f"The section needs Known issues and may only use: {', '.join(HEADINGS)}")
    tested = {version: installed(version) for version in VERSIONS}
    if missing := [f"Fabric API for {version}" for version in VERSIONS if "fabric-api" not in tested[version]]:
        sys.exit("No tested version of " + ", ".join(missing))

    def cell(version, mod):
        return ", ".join(sorted(tested[version].get(mod, ()), key=order)) or "not tested"

    lines = [body, "", "### Requirements", "", "Client only, Java 25. Pick the file for your Minecraft version.", "",
             "| Minecraft | File | Fabric Loader | Fabric API |", "| --- | --- | --- | --- |"]
    lines += [f"| {v} | `{filename(v)}` | {LOCK['games'][v]['loader']} or newer | tested with {cell(v, 'fabric-api')} |" for v in VERSIONS]
    lines += ["", "### Tested with", "", "None of these are required. Other versions may work too.", "",
              f"| Mod | {' | '.join(VERSIONS)} |", "| --- |" + " --- |" * len(VERSIONS)]
    lines += [f"| {title} | {' | '.join(cell(v, mod) for v in VERSIONS)} |" for mod, title in COMPANIONS.items()]
    lines += ["", "`SHA256SUMS.txt` lists the checksums of all files.", ""]
    out = BUILD / "release/notes.md"
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text("\n".join(lines), encoding="utf8", newline="\n")
    print("\n".join(lines))
    print(out)


def main(tag):
    if tag != f"v{VERSION}":
        sys.exit(f"The tag is {tag}, but this source builds version {VERSION}.")
    if commits := published_local_files():
        sys.exit("Local documents were committed: " + ", ".join(commits))
    for version in VERSIONS:
        verify(DIST / filename(version), version)
    checksums()


if __name__ == "__main__":
    if sys.argv[1:] == ["check"]:
        sys.exit(0 if check() else 1)
    if sys.argv[1:2] == ["compare"] and len(sys.argv) == 3:
        sys.exit(0 if compare(Path(sys.argv[2])) else 1)
    if sys.argv[1:] == ["notes"]:
        sys.exit(notes())
    if len(sys.argv) != 2:
        sys.exit("release.py check | notes | compare FOLDER | vVERSION")
    main(sys.argv[1])
