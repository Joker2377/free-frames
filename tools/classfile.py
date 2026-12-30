import struct

SIZES = {3: 4, 4: 4, 5: 8, 6: 8, 7: 2, 8: 2, 9: 4, 10: 4, 11: 4, 12: 4, 15: 3, 16: 2, 17: 4, 18: 4, 19: 2, 20: 2}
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

    def annotations(self):
        found = []
        for _ in range(self.take("H")):
            name, size = self.pool[self.take("H")], self.take("I")
            end = self.at + size
            if name in ("RuntimeVisibleAnnotations", "RuntimeInvisibleAnnotations"):
                found += [self.annotation() for _ in range(self.take("H"))]
            self.at = end
        return found

    def members(self):
        return [dict(access=self.take("H"), name=self.pool[self.take("H")], desc=self.pool[self.take("H")],
                     annotations=self.annotations()) for _ in range(self.take("H"))]


def parse(data):
    reader = Reader(data)
    if reader.take("I") != 0xCAFEBABE:
        raise ValueError("不是 class 檔")
    reader.take("I")
    reader.constants()
    reader.take("H")
    name = reader.class_name(reader.take("H"))
    parent = reader.take("H")
    interfaces = reader.take("H")
    reader.at += 2 * interfaces
    reader.members()
    return dict(name=name, parent=reader.class_name(parent) if parent else None, uses=reader.members_used(), methods=reader.members(), annotations=reader.annotations())
