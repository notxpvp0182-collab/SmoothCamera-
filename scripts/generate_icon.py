#!/usr/bin/env python3
"""
Generates the 128x128 Minecraft-inspired pixel-art icon for Smooth Camera
at src/main/resources/assets/smoothcamera/icon.png (zero external dependencies).
"""
import os
import struct
import zlib

PALETTE = {
    '.': (28, 32, 42, 255),
    'b': (38, 44, 58, 255),
    'c': (210, 218, 230, 255),
    's': (148, 160, 178, 255),
    'd': (68, 78, 96, 255),
    'l': (72, 198, 235, 255),
    'h': (220, 248, 255, 255),
    'w': (112, 230, 210, 255),
    'r': (235, 92, 92, 255),
}

GRID = [
    "................",
    ".bbbbbbbbbbbbbb.",
    ".b............b.",
    ".b...cccc.....b.",
    ".b..cccccc....b.",
    ".b.ccccccccr..b.",
    ".b.ccddddcccs.b.",
    ".b.ccdhlldccs.b.",
    ".b.ccdllldccs.b.",
    ".b.ccddddcccs.b.",
    ".b.ssssssssss.b.",
    ".b............b.",
    ".b.....www....b.",
    ".b...ww...ww..b.",
    ".bbbbbbbbbbbbbb.",
    "................",
]

SCALE = 8
SIZE = 16 * SCALE  # 128x128


def make_chunk(chunk_type: bytes, data: bytes) -> bytes:
    crc = zlib.crc32(chunk_type + data) & 0xFFFFFFFF
    return struct.pack(">I", len(data)) + chunk_type + data + struct.pack(">I", crc)


def write_png(path: str) -> None:
    os.makedirs(os.path.dirname(path), exist_ok=True)
    raw = bytearray()
    for y in range(SIZE):
        raw.append(0)
        gy = y // SCALE
        for x in range(SIZE):
            gx = x // SCALE
            r, g, b, a = PALETTE[GRID[gy][gx]]
            raw.extend((r, g, b, a))

    ihdr = struct.pack(">IIBBBBB", SIZE, SIZE, 8, 6, 0, 0, 0)
    idat = zlib.compress(bytes(raw), level=9)

    png = bytearray(b"\x89PNG\r\n\x1a\n")
    png.extend(make_chunk(b"IHDR", ihdr))
    png.extend(make_chunk(b"IDAT", idat))
    png.extend(make_chunk(b"IEND", b""))

    with open(path, "wb") as f:
        f.write(png)
    print(f"Generated {path} ({SIZE}x{SIZE} RGBA PNG)")


if __name__ == "__main__":
    out_path = os.path.join("src", "main", "resources", "assets", "smoothcamera", "icon.png")
    write_png(out_path)
