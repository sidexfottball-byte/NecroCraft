#!/usr/bin/env python3
"""Regenerate release-only NCPM v1 meshes without modifying authored assets."""
import argparse
from array import array
from contextlib import ExitStack
from hashlib import sha256
from pathlib import Path
import gzip
import struct
import sys
import zipfile
import zlib

LIMIT = 24 * 1024 * 1024
BASE = Path("assets/necrocraft/models/entity")
TOP = struct.Struct(">4sBBHII")
SHAPE = struct.Struct(">HHHH")
PART = struct.Struct(">HH")
SCHEMAS = {
    # signature, byte width of clip header, fixed clip count for quad formats
    "acid_spider": (b"ACD1", 5, 7),
    "boulder_spider": (b"BOU1", 1, None),
    "crystal_spider": (b"CRY1", 3, 8),
    "drill_spider": (b"DRI1", 1, None),
    "hammer_spider": (b"HAM1", 1, None),
    "hook_spider": (b"HSP1", 1, None),
    "incubator": (b"INC1", 3, 8),
    "parasite_spider": (b"PAR1", 3, 6),
    "scorpion_spider": (b"SCP3", 3, 15),
    "shieldbearer": (b"SHB1", 1, None),
}


def require(ok, message):
    if not ok:
        raise ValueError(message)


class Reader:
    def __init__(self, data):
        self.data = memoryview(data)
        self.at = 0

    def take(self, n):
        require(0 <= n <= len(self.data) - self.at, "truncated mesh")
        start = self.at
        self.at += n
        return self.data[start:self.at]

    def read(self, record):
        return record.unpack(self.take(record.size))

    def done(self):
        require(self.at == len(self.data), "trailing mesh data")


def mesh_clips(name, raw):
    signature, header_size, expected_clips = SCHEMAS[name]
    r = Reader(raw)
    require(bytes(r.take(4)) == signature, "wrong classic mesh signature")
    if header_size == 1:
        vertices, clips = r.read(struct.Struct(">HB"))
        require(3 <= vertices <= 9000 and vertices % 3 == 0, "invalid vertex count")
        r.take(vertices * 12)
    else:
        clips = r.take(1)[0]
        require(clips == expected_clips, "wrong classic clip count")
        if name == "scorpion_spider":
            quads, = r.read(struct.Struct(">H"))
            r.take(quads * 4)
    require(1 <= r.at <= 131072 and 1 <= clips <= 64, "invalid legacy prelude")
    prefix = raw[:r.at]
    records = []
    for _ in range(clips):
        h = bytes(r.take(header_size))
        frames = h[0]
        width = vertices * 3 if header_size == 1 else int.from_bytes(h[1:3], "big") * 16
        if name == "scorpion_spider":
            require(width == quads * 16, "scorpion quad count changed")
        require(1 <= frames <= 1024 and 1 <= width <= 32768, "invalid classic clip shape")
        records.append((width, frames, h, r.take(frames * width * 4)))
    r.done()
    return prefix, records


def gzip_payload(data):
    enc = zlib.compressobj(9, zlib.DEFLATED, -15)
    return (b"\x1f\x8b\x08\x00\x00\x00\x00\x00\x02\xff"
            + enc.compress(data) + enc.flush()
            + struct.pack("<II", zlib.crc32(data), len(data)))


def encode(name, raw):
    require(1 <= len(raw) <= LIMIT, "classic mesh exceeds size limit")
    prelude, clips = mesh_clips(name, raw)
    groups = []
    for clip in clips:
        if not groups or groups[-1][0][0] != clip[0]:
            groups.append([])
        groups[-1].append(clip)
    require(len(groups) <= 32, "too many groups")
    out = bytearray(TOP.pack(b"NCPM", 1, 0, len(groups), len(raw), len(prelude)))
    out.extend(prelude)
    for group in groups:
        width = group[0][0]
        rows = sum(c[1] for c in group)
        require(1 <= rows <= 1024, "group frame count exceeds limit")
        matrix = memoryview(b"".join(c[3] for c in group))
        seen = {}
        maps = array("H")
        for lane in range(width):
            at = lane * 4
            stride = width * 4
            key = b"".join(matrix[at+d::stride].tobytes() for d in range(4))
            maps.append(seen.setdefault(key, len(seen)))
        unique = len(seen)
        out.extend(SHAPE.pack(width, unique, rows, len(group)))
        for _, frames, header, _ in group:
            out.extend(PART.pack(len(header), frames))
            out.extend(header)
        if sys.byteorder == "little":
            maps.byteswap()
        out.extend(maps.tobytes())
        pitch = unique * rows
        deltas = bytearray(4 * pitch)
        for key, idx in seen.items():
            previous = 0
            offset = idx * rows
            for row, (a, b, c, d) in enumerate(zip(key[:rows], key[rows:2*rows],
                                                  key[2*rows:3*rows], key[3*rows:])):
                value = (a << 24) | (b << 16) | (c << 8) | d
                delta = (value - previous) & 0xFFFFFFFF
                previous = value
                n = offset + row
                deltas[n] = delta >> 24
                deltas[n + pitch] = (delta >> 16) & 255
                deltas[n + 2*pitch] = (delta >> 8) & 255
                deltas[n + 3*pitch] = delta & 255
        out.extend(deltas)
    return gzip_payload(out)


def decode(packed):
    """Independent inverse, reconstructing frame rows via accumulated bits."""
    r = Reader(gzip.decompress(packed))
    magic, version, flags, groups, length, prelude = r.read(TOP)
    require((magic, version, flags) == (b"NCPM", 1, 0), "unsupported packed header")
    require(1 <= groups <= 32 and 1 <= prelude <= min(length, 131072)
            and length <= LIMIT, "invalid packed length")
    out = bytearray(r.take(prelude))
    for _ in range(groups):
        width, unique, rows, count = r.read(SHAPE)
        require(1 <= unique <= width <= 32768 and 1 <= rows <= 1024
                and 1 <= count <= 64, "invalid group shape")
        clips = []
        for __ in range(count):
            header_len, frames = r.read(PART)
            require(1 <= header_len <= 64 and 1 <= frames <= rows, "invalid packed clip shape")
            clips.append((r.take(header_len), frames))
        require(sum(c[1] for c in clips) == rows, "frame counts differ")
        require(len(out) + width * rows * 4 + sum(len(c[0]) for c in clips) <= length,
                "decoded length exceeded")
        indexes = struct.unpack(f">{width}H", r.take(2 * width))
        require(max(indexes) < unique, "invalid coordinate index")
        pitch = unique * rows
        plane = r.take(4 * pitch)
        previous = [0] * unique
        row = 0
        for header, frames in clips:
            out.extend(header)
            for _ in range(frames):
                for lane in range(unique):
                    p = lane * rows + row
                    delta = ((plane[p] << 24) | (plane[p+pitch] << 16)
                             | (plane[p+2*pitch] << 8) | plane[p+3*pitch])
                    previous[lane] = (previous[lane] + delta) & 0xFFFFFFFF
                values = array("I", (previous[i] for i in indexes))
                require(values.itemsize == 4, "unsupported native unsigned int size")
                if sys.byteorder == "little":
                    values.byteswap()
                out.extend(values.tobytes())
                row += 1
    r.done()
    require(len(out) == length, "decoded length differs")
    return out


def digest(data):
    return sha256(data).hexdigest()


def zip_size(data):
    enc = zlib.compressobj(6, zlib.DEFLATED, -15)
    return len(enc.compress(data)) + len(enc.flush())


def main():
    root = Path(__file__).resolve().parents[2]
    parser = argparse.ArgumentParser(description=__doc__)
    source = parser.add_mutually_exclusive_group()
    source.add_argument("--jar", type=Path, help="read classic inputs from the approved release JAR")
    source.add_argument("--source-dir", type=Path, default=root / "src/main/resources",
                        help="classic resource root (contains assets/)")
    parser.add_argument("--out-dir", type=Path, default=root / "assets-source/packed-spider-meshes")
    parser.add_argument("--check", action="store_true", help="check outputs instead of writing")
    a = parser.parse_args()
    require(a.jar or not a.out_dir.resolve().is_relative_to(a.source_dir.resolve()),
            "output must not be within the classic resource tree")
    manifest = ["name\tlegacy_gz_sha256\tlegacy_raw_sha256\tpacked_gz_sha256"
                "\tbytes_legacy_raw\tbytes_packed_gz"]
    totals = [0, 0]
    with ExitStack() as stack:
        jar = stack.enter_context(zipfile.ZipFile(a.jar)) if a.jar else None
        for name in SCHEMAS:
            entry = BASE / (name + ".mesh.gz")
            classic = jar.read(entry.as_posix()) if jar else (a.source_dir / entry).read_bytes()
            raw = gzip.decompress(classic)
            path = a.out_dir / entry
            if a.check:
                # The checked-in stream may have been produced by a different zlib release.
                packed = path.read_bytes()
            else:
                packed = encode(name, raw)
            require(decode(packed) == raw, f"{name}: packed inverse differs from classic bytes")
            if not a.check:
                path.parent.mkdir(parents=True, exist_ok=True)
                path.write_bytes(packed)
            manifest.append("\t".join((entry.name, digest(classic), digest(raw),
                                      digest(packed), str(len(raw)), str(len(packed)))))
            old_size = jar.getinfo(entry.as_posix()).compress_size if jar else zip_size(classic)
            new_size = zip_size(packed)
            totals[0] += old_size
            totals[1] += new_size
            print(f"{entry.name}: inverse SHA256={digest(raw)} zip {old_size} -> {new_size}", flush=True)
            del raw, classic, packed
    metadata = ("\n".join(manifest) + "\n").encode("ascii")
    path = a.out_dir / "manifest.tsv"
    if a.check:
        require(path.read_bytes() == metadata, "manifest does not match checked outputs")
    else:
        path.write_bytes(metadata)
    print(f"ZIP payload: {totals[0]} -> {totals[1]} bytes, save {totals[0]-totals[1]}", flush=True)


if __name__ == "__main__":
    main()
