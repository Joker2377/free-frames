import json
import struct
import zipfile
import zlib

from build import json_bytes


class FixtureZip(zipfile.ZipFile):
    def writestr(self, name, contents):
        item = zipfile.ZipInfo(name, (2026, 1, 1, 0, 0, 0))
        item.compress_type = zipfile.ZIP_DEFLATED
        super().writestr(item, contents)


def texture(i, size):
    def chunk(name, data):
        return struct.pack(">I", len(data)) + name + data + struct.pack(">I", zlib.crc32(name + data))
    header = struct.pack(">IIBBBBB", size, size, 8, 6, 0, 0, 0)
    rows = bytearray()
    for y in range(size):
        rows.append(0)
        for x in range(size):
            rows.extend([(i + 17 * x) % 256, 17 * y % 256, i % 193, 255 if (x+y+i)%3 else 0])
    return b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", header) + chunk(b"IDAT", zlib.compress(bytes(rows))) + chunk(b"IEND", b"")


def generate(g, folder, heavy=False, missing_language=False):
    with zipfile.ZipFile(g.jar) as z:
        rev = json.loads(z.read("version.json"))["pack_version"]
    fmt = [rev["resource_major"], rev["resource_minor"]]
    rng = {"min_format": fmt, "max_format": fmt}
    dest = folder / "resourcepacks"
    dest.mkdir()
    for i in range(3):
        meta = {"pack": {"description": f"Free Frames test pack {i}", **rng}}
        if i == 0:
            meta["overlays"] = {"entries": [{"directory": "layer", **rng}]}
            if missing_language:
                meta["language"] = {"lw_zz": {"name": "Missing", "region": "Test", "bidirectional": False}}
        with FixtureZip(dest / f"fixture{i}.zip", "w") as pack:
            pack.writestr("pack.mcmeta", json_bytes(meta))
            pack.writestr("assets/lwcheck/probe/order.txt", f"layer-{i}")
            if i:
                continue
            pack.writestr("assets/lwcheck/probe/overlay.txt", "wrong")
            pack.writestr("layer/assets/lwcheck/probe/overlay.txt", "winner")
            pack.writestr("layer/assets/lwoverlay/probe/exclusive.txt", "overlay-only")
            pack.writestr("data/lwdata/probe/probe.txt", "server")
            pack.writestr("assets/lwcheck/lang/en_us.json", json_bytes({"lwcheck.test": "from ZIP"}))
            pack.writestr("assets/lwcheck/lang/zh_tw.json", json_bytes({"lwcheck.test": "繁中資源包"}))
            pack.writestr("assets/lwcheck/font/check.json", json_bytes({"providers": [
                {"type": "space", "advances": {chr(0xe100 + key): 6 + (key % 3)}} for key in range(2048 if heavy else 256)]}))
            for key in range(48000 if heavy else 12000):
                pack.writestr(f"assets/lwcheck/probe/bucket{key%50}/file{key}.txt", f"payload-{key}")
            for key in range(6144 if heavy else 512):
                pack.writestr(f"assets/lwcheck/models/block/check{key}.json",
                              json_bytes({"parent": "minecraft:block/cube_all", "textures": {"all": f"lwcheck:block/check{key}"}}))
                pack.writestr(f"assets/lwcheck/textures/block/check{key}.png", texture(key, 32 if heavy else 16))
