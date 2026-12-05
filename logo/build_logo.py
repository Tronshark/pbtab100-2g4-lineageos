#!/usr/bin/env python3
"""Replace the boot-splash frames inside a MediaTek logo.img (PBTAB100-2G4).

Usage:
    python build_logo.py
    python build_logo.py --png my_splash.png --out my_logo.img
    python build_logo.py --bits 5 --no-preview

Container facts (8 MiB `logo` partition):
  * header at 0x200: uint32 count, uint32 size_field, count uint32 offsets
  * each slot is a zlib stream; slot i spans
        base + offsets[i] .. base + offsets[i+1]
    and the last slot ends at base + align4(size_field)
  * the certificate (magic 88 16 88 58) starts there and must stay at that
    offset, so the total size of the rewritten slots is capped
  * slots 0..3 are the four boot-splash frames; they are replaced by four
    copies of the new image
  * slots 4..41 are the charging animation / misc images and are kept
    byte-for-byte

Pixel format (confirmed on hardware):
  * the splash is stored as 600x1024 portrait, bytes B, G, R, A
  * slot 0 of the stock image cross-correlates with a real framebuffer
    capture at >0.95 per channel in B/G/R order; RGBA would swap red and blue
  * the panel is native 1024x600, so the image is rotated when displayed

Size budget:
  * an 8-bit-per-channel 600x1024x4 frame is ~482 KB compressed; four of them
    do not fit in the ~917 KB slot area
  * 6 bits per channel -> ~131 KB per frame, four frames fit with room to
    spare and keep gradients smooth (5-bit and 4-bit also fit)
"""

from __future__ import annotations

import argparse
import hashlib
import struct
import sys
import zlib
from pathlib import Path

import numpy as np
from PIL import Image

BASE = 0x200
CERT_MAGIC = bytes.fromhex("88168858")
W, H = 600, 1024  # portrait, as stored
BOOT_SLOTS = 4

# Reference build (stock container + Rockstar_logo_centered.png at 6 bits).
EXPECTED_SHA = "CA126EDB27F9EC4173DB578F209DAF7EAC75C92D0325A0E0943E5765A848220E"


def read_container(path: Path):
    data = path.read_bytes()
    count, size_field = struct.unpack_from("<II", data, BASE)
    offsets = list(struct.unpack_from("<%dI" % count, data, BASE + 8))
    cert = BASE + ((size_field + 3) & ~3)
    if data[cert:cert + 4] != CERT_MAGIC:
        sys.exit("certificate magic not found at 0x%x - not an MTK logo image" % cert)
    slots = []
    for i in range(count):
        start = BASE + offsets[i]
        end = BASE + offsets[i + 1] if i + 1 < count else cert
        slots.append(data[start:end])
        zlib.decompress(slots[-1])  # validate
    return data, count, size_field, offsets, cert, slots


def image_to_bgra(png: Path, bits: int) -> bytes:
    im = Image.open(png).convert("RGB")
    if im.size != (W, H):
        print("resizing %dx%d -> %dx%d" % (im.width, im.height, W, H))
        im = im.resize((W, H), Image.LANCZOS)
    rgb = np.asarray(im, dtype=np.float64)
    q = float((1 << bits) - 1)
    n = np.clip(np.round(rgb / 255.0 * q) / q * 255.0 + 0.5, 0, 255).astype(np.uint8)
    out = np.empty((H, W, 4), np.uint8)
    out[..., 0] = n[..., 2]  # B
    out[..., 1] = n[..., 1]  # G
    out[..., 2] = n[..., 0]  # R
    out[..., 3] = 255        # A
    return out.tobytes()


def main() -> None:
    here = Path(__file__).resolve().parent
    ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    ap.add_argument("--stock", default=str(here.parent / "stock" / "logo.img"))
    ap.add_argument("--png", default=str(here / "logo_rockstar.png"))
    ap.add_argument("--out", default=str(here / "logo_rockstar.img"))
    ap.add_argument("--bits", type=int, default=6, choices=(4, 5, 6, 8))
    ap.add_argument("--preview", default=str(here / "logo_rockstar_preview.png"))
    ap.add_argument("--no-preview", action="store_true")
    ap.add_argument("--no-expect", action="store_true",
                    help="do not fail when the output hash differs from the reference build")
    args = ap.parse_args()

    data, count, size_field, offsets, cert, slots = read_container(Path(args.stock))
    if count < BOOT_SLOTS:
        sys.exit("only %d slots, expected at least %d" % (count, BOOT_SLOTS))

    raw = image_to_bgra(Path(args.png), args.bits)
    blob = zlib.compress(raw, 9)
    new_slots = [blob] * BOOT_SLOTS + slots[BOOT_SLOTS:]

    start = offsets[0]
    capacity = cert - BASE
    needed = start + sum(len(s) for s in new_slots)
    print("frame: %d bytes raw -> %d bytes zlib" % (len(raw), len(blob)))
    print("slots need %d bytes, container has %d (%+d)" % (needed, capacity, capacity - needed))
    if needed > capacity:
        sys.exit("does not fit - use --bits 5 or --bits 4")

    out = bytearray(data)
    out[BASE + start:cert] = b"\x00" * (cert - (BASE + start))
    struct.pack_into("<II", out, BASE, count, size_field)
    pos = start
    for i, slot in enumerate(new_slots):
        struct.pack_into("<I", out, BASE + 8 + i * 4, pos)
        out[BASE + pos:BASE + pos + len(slot)] = slot
        pos += len(slot)

    Path(args.out).write_bytes(out)

    # --- verify the result by reopening it ---
    v = Path(args.out).read_bytes()
    c2, s2 = struct.unpack_from("<II", v, BASE)
    o2 = list(struct.unpack_from("<%dI" % c2, v, BASE + 8))
    cert2 = BASE + ((s2 + 3) & ~3)
    assert v[cert2:cert2 + 4] == CERT_MAGIC, "new certificate magic is wrong"
    frames = []
    for i in range(c2):
        s = BASE + o2[i]
        e = BASE + o2[i + 1] if i + 1 < c2 else cert2
        slot = zlib.decompress(v[s:e])
        if i < BOOT_SLOTS:
            if len(slot) != W * H * 4:
                sys.exit("slot %d decompressed to %d bytes" % (i, len(slot)))
            frames.append(slot)
    assert len(frames) == BOOT_SLOTS

    if not args.no_preview:
        arr = np.frombuffer(frames[0], np.uint8).reshape(H, W, 4)
        Image.fromarray(arr[:, :, 2::-1], "RGB").save(args.preview)
        print("preview %s" % args.preview)

    sha = hashlib.sha256(v).hexdigest().upper()
    print("wrote %s (%d bytes), %d slots" % (args.out, len(v), c2))
    print("sha256 %s" % sha)
    if not args.no_expect and sha != EXPECTED_SHA:
        print("WARNING: hash differs from the verified reference build", file=sys.stderr)
        print("         expected %s" % EXPECTED_SHA, file=sys.stderr)
        sys.exit(1)


if __name__ == "__main__":
    main()
