import struct
import sys
from pathlib import Path

sys.modules.setdefault("numpy", None)
from PIL import Image, ImageChops, ImageDraw, ImageStat


def read(folder):
    data = (Path(folder) / "film/film.bin").read_bytes()
    at = 0
    while at < len(data):
        size, = struct.unpack_from(">H", data, at)
        name = data[at + 2:at + 2 + size].decode()
        at += 2 + size
        time, width, height = struct.unpack_from(">qHH", data, at)
        at += 12
        end = at + width * height * 3
        if end > len(data):
            return
        yield name, time / 1e6, Image.frombytes("RGB", (width, height), data[at:end])
        at = end


def main(folder, sheet=None):
    frames = list(read(folder))
    start = frames[0][1]
    cells = [f[2].resize((13, 7), Image.Resampling.BOX) for f in frames]
    jumps = [0.0] + [sum(ImageStat.Stat(ImageChops.difference(a, b)).mean) / 3 for a, b in zip(cells, cells[1:])]
    pages = [i for i in range(1, len(frames)) if frames[i][0] != frames[i - 1][0]]
    print(f"{len(frames)} frames, largest change {max(jumps):.1f}, changes above 12: {sum(j > 12 for j in jumps)}")
    for i in sorted({*pages, *(i for i, j in enumerate(jumps) if j > 12)}):
        gap = frames[i][1] - frames[i - 1][1]
        print(f"{frames[i][1] - start:8.0f} ms  {frames[i - 1][0]:>22} -> {frames[i][0]:<22} change {jumps[i]:5.1f}  frame {gap:5.0f} ms")
    if sheet:
        wanted, last = [], None
        for i in range(len(frames)):
            if i in pages or last is None or frames[i][1] - last >= 60:
                wanted.append(i)
                last = frames[i][1]
        columns = 8
        width, height = frames[0][2].size
        canvas = Image.new("RGB", (columns * width, -(-len(wanted) // columns) * (height + 12)))
        pen = ImageDraw.Draw(canvas)
        for k, i in enumerate(wanted):
            x, y = k % columns * width, k // columns * (height + 12)
            canvas.paste(frames[i][2], (x, y + 12))
            pen.text((x + 2, y), f"{frames[i][1] - start:.0f} {frames[i][0]}", fill="yellow")
        canvas.save(sheet)


if __name__ == "__main__":
    main(*sys.argv[1:])
