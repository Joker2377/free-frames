import hashlib
import struct

SIZES = {3: 4, 4: 4, 5: 8, 6: 8, 7: 2, 8: 2, 9: 4, 10: 4, 11: 4, 12: 4, 15: 3, 16: 2, 17: 4, 18: 4, 19: 2, 20: 2}
CONSTANT_AFTER = {18: 0, **dict.fromkeys([19, 20, *range(178, 185), 187, 189, 192, 193], 0), 185: 2, 186: 2, 197: 1}
OPERANDS = {**dict.fromkeys([16, *range(21, 26), *range(54, 59), 169, 188], 1), **dict.fromkeys([17, 132, *range(153, 169), 198, 199], 2), 200: 4, 201: 4}
PRIVATE, STATIC, SYNTHETIC = 0x2, 0x8, 0x1000


class Reader:
    def __init__(self, data):
        self.data = data
        self.at = 0
        self.pool = {}

    def take(self, kind):
        value, = struct.unpack_from(">" + kind, self.data, self.at)
        self.at += struct.calcsize(kind)
        return value

    def constants(self):
        count, index = self.take("H"), 1
        while index < count:
            tag = self.take("B")
            if tag == 1:
                size = self.take("H")
                self.pool[index] = self.data[self.at:self.at + size].decode("utf-8", "replace")
                self.at += size
            else:
                self.pool[index] = tag, self.data[self.at:self.at + SIZES[tag]]
                self.at += SIZES[tag]
            index += 2 if tag in (5, 6) else 1

    def class_name(self, index):
        return self.pool[struct.unpack(">H", self.pool[index][1])[0]]

    def members_used(self):
        found = set()
        for item in self.pool.values():
            if isinstance(item, tuple) and item[0] in (9, 10, 11):
                owner, member = struct.unpack(">HH", item[1])
                found.add(self.class_name(owner) + "." + self.pool[struct.unpack(">HH", self.pool[member][1])[0]])
        return found

    def constant(self, index):
        item = self.pool[index]
        if isinstance(item, str):
            return item
        tag, raw = item
        if tag in (3, 4, 5, 6):
            return raw.hex()
        if tag == 15:
            return f"{raw[0]} {self.constant(int.from_bytes(raw[1:], 'big'))}"
        if tag in (17, 18):
            return self.constant(int.from_bytes(raw[2:], "big"))
        return ".".join(self.constant(part) for part in struct.unpack(f">{len(raw) // 2}H", raw))

    def instructions(self, code):
        at = 0
        while at < len(code):
            start, op = at, code[at]
            at += 1
            if op in CONSTANT_AFTER:
                wide = 1 if op == 18 else 2
                yield f"{18 if op == 19 else op} {self.constant(int.from_bytes(code[at:at + wide], 'big'))}"
                at += wide + CONSTANT_AFTER[op]
                continue
            if op in (170, 171):
                at += -at % 4
                low, high = struct.unpack_from(">ii", code, at + 4)
                at += 12 + 4 * (high - low + 1) if op == 170 else 8 + 8 * low
            else:
                at += (5 if code[at] == 132 else 3) if op == 196 else OPERANDS.get(op, 0)
            yield str(op) if 153 <= op <= 168 or op >= 198 else code[start:at].hex()

    def value(self):
        tag = chr(self.take("B"))
        if tag == "e":
            self.take("H")
            return self.pool[self.take("H")]
        if tag == "@":
            return self.annotation()
        if tag == "[":
            return [self.value() for _ in range(self.take("H"))]
        constant = self.pool[self.take("H")]
        if tag in "sc":
            return constant
        number, = struct.unpack({3: ">i", 4: ">f", 5: ">q", 6: ">d"}[constant[0]], constant[1])
        return bool(number) if tag == "Z" else number

    def annotation(self):
        kind = self.pool[self.take("H")]
        return {"@": kind[1:-1], **{self.pool[self.take("H")]: self.value() for _ in range(self.take("H"))}}

    def attributes(self):
        found, code = [], b""
        for _ in range(self.take("H")):
            name, size = self.pool[self.take("H")], self.take("I")
            end = self.at + size
            if name in ("RuntimeVisibleAnnotations", "RuntimeInvisibleAnnotations"):
                found += [self.annotation() for _ in range(self.take("H"))]
            elif name == "Code":
                size, = struct.unpack_from(">I", self.data, self.at + 4)
                code = self.data[self.at + 8:self.at + 8 + size]
            self.at = end
        return dict(annotations=found, code=code)

    def members(self):
        return [dict(access=self.take("H"), name=self.pool[self.take("H")], desc=self.pool[self.take("H")],
                     **self.attributes()) for _ in range(self.take("H"))]


def parse(data):
    reader = Reader(data)
    if reader.take("I") != 0xCAFEBABE:
        raise ValueError("Not a class file")
    reader.take("I")
    reader.constants()
    reader.take("H")
    name = reader.class_name(reader.take("H"))
    parent = reader.take("H")
    interfaces = reader.take("H")
    reader.at += 2 * interfaces
    reader.members()
    return dict(name=name, parent=reader.class_name(parent) if parent else None, uses=reader.members_used(), methods=reader.members(), annotations=reader.attributes()["annotations"], reader=reader)


def digest(node, handler):
    reader, wanted, seen, text = node["reader"], {handler}, set(), []
    while wanted - seen:
        name = min(wanted - seen)
        seen.add(name)
        for method in node["methods"]:
            if method["name"] == name or method["name"].startswith(f"lambda${name}$"):
                lines = list(reader.instructions(method["code"]))
                text += [method["name"] + method["desc"], *lines]
                wanted |= {line.split(" ", 1)[1][len(node["name"]) + 1:].split(".")[0] for line in lines if " " + node["name"] + "." in line and line[:3] in ("182", "183", "184", "185")}
    return hashlib.sha256("\n".join(text).encode()).hexdigest()
