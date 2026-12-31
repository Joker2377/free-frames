import io
import json
import struct
import warnings
import zipfile
import zlib

from build import json_bytes


class FixtureZip(zipfile.ZipFile):
    def writestr(self, name, contents):
        item = zipfile.ZipInfo(name, (2026, 1, 1, 0, 0, 0))
        item.compress_type = zipfile.ZIP_DEFLATED
        super().writestr(item, contents)


def texture(i, width, height=None):
    height = height or width

    def chunk(name, data):
        return struct.pack(">I", len(data)) + name + data + struct.pack(">I", zlib.crc32(name + data))
    header = struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0)
    rows = bytearray()
    for y in range(height):
        rows.append(0)
        for x in range(width):
            rows.extend([(i + 17 * x) % 256, 17 * y % 256, i % 193, 255 if (x+y+i)%3 else 0])
    return b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", header) + chunk(b"IDAT", zlib.compress(bytes(rows))) + chunk(b"IEND", b"")


def outline_font(text):
    codes = sorted(map(ord, text))
    glyph = struct.pack(">hhhhhHH4B4h4h", 1, 0, 0, 512, 700, 3, 0, 1, 1, 1, 1, 0, 0, 512, 0, 0, 700, 0, -700)
    segments = [*codes, 0xFFFF]
    size, power = len(segments), len(segments).bit_length() - 1
    mapping = struct.pack(">7H", 4, 16 + 8 * size, 0, 2 * size, 2 << power, power, 2 * size - (2 << power))
    mapping += struct.pack(f">{size}HH{size}H", *segments, 0, *segments)
    mapping += struct.pack(f">{size}H{size}H", *((i + 1 - code) % 65536 for i, code in enumerate(segments)), *[0] * size)
    count = len(codes) + 1
    tables = {
        b"cmap": struct.pack(">HHHHI", 0, 1, 3, 1, 12) + mapping,
        b"glyf": glyph * len(codes),
        b"head": struct.pack(">IIIIHHQQhhhhHHhhh", 0x10000, 0x10000, 0, 0x5F0F3CF5, 0, 1000, 0, 0, 0, 0, 512, 700, 0, 8, 2, 1, 0),
        b"hhea": struct.pack(">IhhhHhhhhhhhhhhhH", 0x10000, 800, -200, 0, 1000, 0, 0, 512, 1, 0, 0, 0, 0, 0, 0, 0, count),
        b"hmtx": b"".join(struct.pack(">Hh", 400 + 60 * i, 0) for i in range(count)),
        b"loca": struct.pack(f">{count + 1}I", 0, *(len(glyph) * i for i in range(count))),
        b"maxp": struct.pack(">I14H", 0x10000, count, 4, 1, 0, 0, 1, 0, 0, 0, 0, 0, 0, 0, 0),
    }
    offset, directory, body = 12 + 16 * len(tables), b"", b""
    for name, data in tables.items():
        data += bytes(-len(data) % 4)
        directory += struct.pack(">4sIII", name, sum(struct.unpack(f">{len(data) // 4}I", data)) % 2**32, offset + len(body), len(data))
        body += data
    return struct.pack(">IHHHH", 0x10000, len(tables), 64, 2, 16 * len(tables) - 64) + directory + body


def hex_font():
    data = io.BytesIO()
    with FixtureZip(data, "w") as pack:
        pack.writestr("styled.hex", "".join(f"{code:04X}:{(code * 0x10001 | 1) & 0xFFFFFFFF:08X}" + "3C" * 28 + "\n" for code in range(0xE200, 0xE220)))
    return data.getvalue()


def styled_files(version):
    exact = {"min_format": version, "max_format": version}
    movie = {"animation": {"width": 16, "height": 32, "frametime": 3, "interpolate": True, "frames": [2, {"index": 0, "time": 5}, 1]}}
    fonts = {
        "minecraft/font/default": [{"type": "bitmap", "file": "styled:font/letters.png", "height": 8, "ascent": 7, "chars": ["Line", "0123", "★✪\ue300\ue301"]},
                                   {"type": "space", "advances": {"\uf801": -1, "\uf802": -8, "\uf821": 16, "\u2009": 2.5}}],
        "styled/font/outline": [{"type": "ttf", "file": "styled:outline.ttf", "size": 9, "oversample": 4, "shift": [0, 0.5], "skip": "b"},
                                {"type": "reference", "id": "minecraft:default"}],
        "styled/font/hex": [{"type": "unihex", "hex_file": "styled:font/hex.zip", "filter": {"uniform": False},
                             "size_overrides": [{"from": "\ue200", "to": "\ue20f", "left": 2, "right": 11}]},
                            {"type": "reference", "id": "minecraft:include/space"}],
    }
    files = {f"assets/{name}.json": json_bytes({"providers": providers}) for name, providers in fonts.items()}
    files |= {
        "pack.mcmeta": json_bytes({"pack": {"description": "styled", **exact}, "overlays": {"entries": [{"directory": "winter", **exact}]},
                                   "filter": {"block": [{"namespace": "styled", "path": "textures/block/blocked.*"}, {"path": "styled/gone/.*"}]},
                                   "language": {"st_yl": {"name": "Styled", "region": "Test", "bidirectional": True}}}),
        "assets/styled/font/hex.zip": hex_font(),
        "assets/styled/font/outline.ttf": outline_font("Abcé石"),
        "assets/styled/textures/font/letters.png": texture(3, 64, 48),
        "assets/styled/textures/block/movie.png": texture(5, 16, 96),
        "assets/styled/textures/block/movie.png.mcmeta": json_bytes(movie),
        "assets/styled/textures/block/large.png": texture(6, 256),
        "assets/styled/textures/block/wide.png": texture(7, 48, 16),
        "assets/styled/textures/block/a/b/c/d/deep.png": texture(8, 16),
        "assets/styled/textures/block/Upper.png": texture(9, 16),
        "assets/styled/textures/block/石頭.png": texture(10, 16),
        "assets/styled/textures/de_de/block/wide.png": texture(17, 32, 64),
        "assets/styled/textures/item/small.png": texture(11, 8),
        "assets/minecraft/textures/block/sponge.png": texture(12, 64),
        "assets/minecraft/textures/gui/sprites/widget/button.png": texture(13, 400, 40),
        "assets/minecraft/textures/gui/sprites/widget/button.png.mcmeta":
            json_bytes({"gui": {"scaling": {"type": "nine_slice", "width": 400, "height": 40, "border": 6}}}),
        "assets/styled/lang/en_us.json": json_bytes({"styled.name": "Styled %s", "menu.options": "Styled options"}),
        "assets/styled/lang/de_de.json": json_bytes({"styled.name": "Gestaltet %s"}),
        "assets/styled/lang/st_yl.json": json_bytes({"styled.name": "%s תצוגה"}),
        "assets/styled/styled/order.txt": b"pack",
        "assets/styled/styled/overlay.txt": b"wrong",
        "winter/assets/styled/styled/overlay.txt": b"winter",
        "winter/assets/styled/textures/block/snow.png": texture(14, 16),
        "winter/assets/snowy/textures/block/flake.png": texture(15, 16),
        "readme/assets/styled/styled/never.txt": b"",
    }
    return files


def styled(version, dest):
    dest.mkdir(exist_ok=True)
    files = styled_files(version)
    with warnings.catch_warnings(), FixtureZip(dest / "styled.zip", "w") as pack:
        warnings.simplefilter("ignore")
        pack.writestr("assets/", "")
        pack.writestr("assets/styled/textures/block/", "")
        for name in sorted(files, reverse=True):
            pack.writestr(name, files[name])
        for name in ("assets/styled/styled/order.txt", "assets/styled/textures/block/wide.png"):
            pack.writestr(name, files[name] if name.endswith("png") else b"second")
        for name in ("assets/styled/styled//double.txt", "assets/styled/styled/../up.txt", "assets/Styled/styled/case.txt", "assets/loose.txt",
                     "assets/styled/loose.txt", "assets/styled/styledmore/near.txt", "__MACOSX/assets/styled/._order.txt", "/assets/styled/styled/root.txt"):
            pack.writestr(name, name)
    lower = {"assets/styled/styled/order.txt": b"folder", "assets/styled/styled/below.txt": b"below", "assets/styled/styled/gone/x.txt": b"kept",
             "assets/styled/textures/block/blocked.png": texture(20, 16), "assets/styled/textures/block/wide.png": texture(21, 32),
             "assets/styled/textures/block/folder.png": texture(22, 16),
             "assets/styled/font/hex.json": json_bytes({"providers": [{"type": "space", "advances": {"\ue200": 30, "\ue2ff": 3}}]})}
    for name, data in {**{k: files[k] for k in ("assets/styled/textures/block/Upper.png", "assets/styled/textures/block/石頭.png")}, **lower,
                       "pack.mcmeta": json_bytes({"pack": {"description": "folder", "min_format": version, "max_format": version}})}.items():
        path = dest / "styled-folder" / name
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(data)
    (dest / "Group").mkdir(exist_ok=True)
    for file, root in (("wrapped.zip", "Wrapped pack/"), ("Group/nested.zip", "")):
        with FixtureZip(dest / file, "w") as pack:
            for name, data in files.items():
                pack.writestr(root + name, data)


def resource_version(jar):
    with zipfile.ZipFile(jar) as z:
        version = json.loads(z.read("version.json"))["pack_version"]
    return [version["resource_major"], version["resource_minor"]]


def generate(g, folder, heavy=False, missing_language=False):
    fmt = resource_version(g.jar)
    rng = {"min_format": fmt, "max_format": fmt}
    dest = folder / "resourcepacks"
    styled(fmt, dest)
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
