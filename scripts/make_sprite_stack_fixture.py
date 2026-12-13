#!/usr/bin/env python3
"""Generate and validate a tiny deterministic 1x4 RGBA PNG fixture.

The fixture is suitable for a future Android image-picker instrumentation test.
It intentionally uses only the Python standard library.
"""
from pathlib import Path
import struct
import zlib

WIDTH, HEIGHT = 160, 48
PANEL = WIDTH // 4
OUTPUT = Path("build/sprite-stack-four-view-fixture.png")
PNG_SIGNATURE = b"\x89PNG\r\n\x1a\n"


def chunk(kind, data):
    body = kind + data
    return struct.pack(">I", len(data)) + body + struct.pack(">I", zlib.crc32(body) & 0xffffffff)


def make_png():
    rows = []
    for y in range(HEIGHT):
        row = bytearray([0])
        for x in range(WIDTH):
            panel = x // PANEL
            px = x % PANEL
            # Four distinguishable opaque silhouettes on transparency.
            inside = False
            if panel == 0:
                inside = 8 <= px < 32 and 8 <= y < 32
            elif panel == 1:
                inside = 5 <= px < 35 and 18 <= y < 26
            elif panel == 2:
                inside = 14 <= px < 26 and 5 <= y < 40
            else:
                inside = (8 <= px < 30 and 10 <= y < 18) or (14 <= px < 24 and 18 <= y < 36)
            row.extend((40 + panel * 30, 90, 150, 255) if inside else (0, 0, 0, 0))
        rows.append(bytes(row))
    raw = b"".join(rows)
    return (
        PNG_SIGNATURE
        + chunk(b"IHDR", struct.pack(">IIBBBBB", WIDTH, HEIGHT, 8, 6, 0, 0, 0))
        + chunk(b"IDAT", zlib.compress(raw))
        + chunk(b"IEND", b"")
    )


def validate_png(data):
    assert data.startswith(PNG_SIGNATURE), "invalid PNG signature"
    offset = len(PNG_SIGNATURE)
    dimensions = None
    saw_end = False
    while offset < len(data):
        if offset + 12 > len(data):
            raise AssertionError("truncated PNG chunk")
        size = struct.unpack(">I", data[offset:offset + 4])[0]
        kind = data[offset + 4:offset + 8]
        end = offset + 12 + size
        if end > len(data):
            raise AssertionError("truncated PNG payload")
        payload = data[offset + 8:offset + 8 + size]
        expected_crc = struct.unpack(">I", data[offset + 8 + size:end])[0]
        assert zlib.crc32(kind + payload) & 0xffffffff == expected_crc, f"bad {kind!r} CRC"
        if kind == b"IHDR":
            dimensions = struct.unpack(">II", payload[:8])
        if kind == b"IEND":
            saw_end = True
            break
        offset = end
    assert dimensions == (WIDTH, HEIGHT), f"unexpected dimensions: {dimensions}"
    assert WIDTH % 4 == 0
    assert saw_end, "missing IEND"
    return dimensions


if __name__ == "__main__":
    OUTPUT.parent.mkdir(parents=True, exist_ok=True)
    image = make_png()
    dims = validate_png(image)
    OUTPUT.write_bytes(image)
    print(f"Generated {OUTPUT} ({dims[0]}x{dims[1]}, four {PANEL}px panels)")
