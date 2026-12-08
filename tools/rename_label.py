"""Replace one string in the global string pool of a compiled resources.arsc.

Used to rename the app ("YuukiGI" -> "Grasscutter"). The pool is rebuilt with the new
string, its offsets are recomputed, and the chunk and table sizes are fixed up.

Usage: rename_label.py <in resources.arsc> <out resources.arsc> <old> <new>
"""
import struct
import sys

RES_STRING_POOL_TYPE = 0x0001
UTF8_FLAG = 0x100


def read_len8(buf, pos):
    n = buf[pos]
    if n & 0x80:
        return ((n & 0x7F) << 8) | buf[pos + 1], pos + 2
    return n, pos + 1


def write_len8(n):
    if n > 0x7FFF:
        raise ValueError("string too long")
    return bytes([0x80 | (n >> 8), n & 0xFF]) if n > 0x7F else bytes([n])


def read_len16(buf, pos):
    n = struct.unpack_from("<H", buf, pos)[0]
    if n & 0x8000:
        return ((n & 0x7FFF) << 16) | struct.unpack_from("<H", buf, pos + 2)[0], pos + 4
    return n, pos + 2


def write_len16(n):
    if n > 0x7FFF:
        return struct.pack("<HH", 0x8000 | (n >> 16), n & 0xFFFF)
    return struct.pack("<H", n)


def main():
    src, dst, old, new = sys.argv[1:5]
    data = bytearray(open(src, "rb").read())
    table_header = struct.unpack_from("<HHI", data, 0)[1]
    pool_start = table_header
    ptype, phead, psize, count, styles, flags, strings_start, styles_start = struct.unpack_from(
        "<HHIIIIII", data, pool_start)
    if ptype != RES_STRING_POOL_TYPE:
        sys.exit("no global string pool")
    utf8 = bool(flags & UTF8_FLAG)
    offsets = struct.unpack_from(f"<{count}I", data, pool_start + phead)
    base = pool_start + strings_start
    strings = []
    for off in offsets:
        pos = base + off
        if utf8:
            _, pos = read_len8(data, pos)
            blen, pos = read_len8(data, pos)
            strings.append(bytes(data[pos:pos + blen]).decode("utf-8"))
        else:
            clen, pos = read_len16(data, pos)
            strings.append(bytes(data[pos:pos + clen * 2]).decode("utf-16-le"))
    hits = [i for i, s in enumerate(strings) if s == old]
    if not hits:
        sys.exit(f"{old!r} not found")
    for i in hits:
        strings[i] = new

    blob = bytearray()
    new_offsets = []
    for s in strings:
        new_offsets.append(len(blob))
        if utf8:
            raw = s.encode("utf-8")
            blob += write_len8(len(s.encode("utf-16-le")) // 2) + write_len8(len(raw)) + raw + b"\0"
        else:
            raw = s.encode("utf-16-le")
            blob += write_len16(len(raw) // 2) + raw + b"\0\0"
    while len(blob) % 4:
        blob += b"\0"

    style_offsets_start = pool_start + phead + count * 4
    style_offsets = bytes(data[style_offsets_start:style_offsets_start + styles * 4])
    old_strings_end = pool_start + (styles_start if styles else psize)
    style_data = bytes(data[old_strings_end:pool_start + psize]) if styles else b""

    new_strings_start = phead + count * 4 + styles * 4
    new_styles_start = new_strings_start + len(blob) if styles else 0
    pool = bytearray(struct.pack("<HHIIIIII", ptype, phead, 0, count, styles, flags,
                                 new_strings_start, new_styles_start))
    pool += bytes(data[pool_start + 28:pool_start + phead])
    pool += struct.pack(f"<{count}I", *new_offsets) + style_offsets + blob + style_data
    struct.pack_into("<I", pool, 4, len(pool))

    out = data[:pool_start] + pool + data[pool_start + psize:]
    struct.pack_into("<I", out, 4, len(out))
    open(dst, "wb").write(out)
    print(f"renamed {len(hits)} x {old!r} -> {new!r}")


if __name__ == "__main__":
    main()
