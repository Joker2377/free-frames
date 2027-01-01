from __future__ import annotations

import argparse
import json
import zipfile
from pathlib import Path

from environment import DIST, LOCK, ROOT, VERSIONS, Game, layer_sources, oldest_fabric_api, sha

VERSION = "0.5.0"
RESOURCES = ROOT / "src/main/resources"


def json_bytes(obj):
    return (json.dumps(obj, ensure_ascii=False, indent=2) + "\n").encode("utf-8")


def jar(path, entries):
    path.parent.mkdir(parents=True, exist_ok=True)
    tmp = path.with_suffix(".jar.part")
    with zipfile.ZipFile(tmp, "w", compression=zipfile.ZIP_DEFLATED) as z:
        for name, content in sorted(entries.items()):
            zi = zipfile.ZipInfo(name, date_time=(2026, 1, 1, 0, 0, 0))
            zi.compress_type = zipfile.ZIP_STORED if name.endswith((".png", ".jar")) else zipfile.ZIP_DEFLATED
            zi.external_attr = 0o100644 << 16
            z.writestr(zi, content)
    with zipfile.ZipFile(tmp) as z:
        if z.testzip() is not None:
            raise ValueError(f"Damaged archive {tmp}")
    tmp.replace(path)


def tree(root):
    return {p.relative_to(root).as_posix(): p.read_bytes() for p in root.rglob("*") if p.is_file()}


def version_layers(v, base=ROOT / "src"):
    order = list(VERSIONS)
    layers = [base / "main"] if (base / "main").is_dir() else [base]
    for folder in sorted(base.iterdir()):
        first, _, last = folder.name.partition("-")
        if first not in order:
            continue
        if order.index(first) <= order.index(v) <= order.index(last or first):
            layers.append(folder)
    return layers


def filename(v):
    return f"FreeFrames-{VERSION}-Fabric-{v}.jar"


def metadata(v):
    meta = json.loads((RESOURCES / "fabric.mod.json").read_bytes())
    meta["version"] = f"{VERSION}+mc{v}"
    meta["depends"].update(minecraft="=" + v, fabricloader=">=" + LOCK["games"][v]["loader"], **{"fabric-api": ">=" + oldest_fabric_api(v)})
    return meta


def build(v):
    print(f"Building for Minecraft {v}", flush=True)
    game = Game(v)
    libraries = game.fabric_modules()
    layers = version_layers(v)
    sources = layer_sources(*(layer / "java" for layer in layers))
    compiled = game.javac("classes", sources.values(), libraries)
    entries = tree(compiled)
    for layer in layers:
        entries.update(tree(layer / "resources"))
    mixins = json.loads(entries["freeframes.mixins.json"])
    mixins["client"] = sorted(Path(name).stem for name in sources if name.startswith("dev/freeframes/optimize/"))
    entries["freeframes.mixins.json"] = json_bytes(mixins)
    entries["fabric.mod.json"] = json_bytes(metadata(v))
    entries["META-INF/MANIFEST.MF"] = b"Manifest-Version: 1.0\r\nFabric-Mapping-Namespace: official\r\n\r\n"
    entries["NOTICE"] = (ROOT / "NOTICE").read_bytes()
    entries["LICENSE"] = (ROOT / "LICENSE").read_bytes()
    for key in entries:
        if key.endswith((".json", ".txt")) or key in ("LICENSE", "NOTICE"):
            entries[key] = entries[key].replace(b"\r\n", b"\n")
    out = DIST / filename(v)
    staged = out.with_suffix(".staged")
    jar(staged, entries)
    verify(staged, v)
    staged.replace(out)
    print(out.name, sha(out), flush=True)
    return out


def verify(path, v):
    with zipfile.ZipFile(path) as z:
        files = set(z.namelist())
        if len(files) != len(z.namelist()) or z.testzip() is not None:
            raise ValueError(f"Invalid archive {path}")
        meta = json.loads(z.read("fabric.mod.json"))
        if meta != metadata(v) or meta["id"] != "freeframes" or meta.get("jars") or meta["environment"] != "client":
            raise ValueError("Invalid standalone mod metadata")
        if meta["mixins"] != ["freeframes.mixins.json"]:
            raise ValueError("Unexpected mixin configuration")
        allowed = {"fabric.mod.json", "freeframes.mixins.json", "META-INF/MANIFEST.MF", "LICENSE", "NOTICE",
                   *("assets/freeframes/lang/" + lang + ".json" for lang in ("en_us", "zh_tw", "zh_cn"))}
        allowed.add("assets/freeframes/menu.png")
        if "icon" in meta:
            allowed.add(meta["icon"])
        if missing := allowed - files:
            raise ValueError(f"Missing resources {missing}")
        sources = ROOT / "src"
        for name in files - allowed:
            if not name.startswith("dev/freeframes/") or not name.endswith(".class") or ".." in name or "\\" in name:
                raise ValueError(f"Non-project file in release: {name}")
            source = name[:-6].split("$")[0] + ".java"
            if not any(sources.glob("*/java/" + source)):
                raise ValueError(f"Unexpected class: {name}")
        config = json.loads(z.read("freeframes.mixins.json"))
        hooks = config["client"]
        if len(set(hooks)) != len(hooks):
            raise ValueError("Duplicate mixin")
        classes = [config["plugin"], *(config["package"] + "." + hook for hook in hooks)]
        for entrypoints in meta["entrypoints"].values():
            classes.extend(entrypoints)
        for cls in classes:
            if cls.replace(".", "/") + ".class" not in files:
                raise ValueError(f"Missing class {cls}")
        languages = [json.loads(z.read(name)) for name in allowed if "/lang/" in name]
        if any(lang.keys() != languages[0].keys() or not all(lang.values()) for lang in languages):
            raise ValueError("Translations do not match")


def checksums():
    hashes = [f"{sha(file)}  {file.name}" for v in VERSIONS if (file := DIST / filename(v)).exists()]
    (DIST / "SHA256SUMS.txt").write_text("\n".join(hashes) + "\n", encoding="ascii", newline="\n")


if __name__ == "__main__":
    cli = argparse.ArgumentParser()
    cli.add_argument("versions", nargs="*", metavar="MC")
    args = cli.parse_args()
    for version in args.versions or VERSIONS:
        if version not in VERSIONS:
            cli.error("Unsupported version " + version)
        build(version)
    checksums()
