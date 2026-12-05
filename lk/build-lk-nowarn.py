#!/usr/bin/env python3
"""Build lk-nowarn.img from the stock lk image (PBTAB100-2G4).

Two changes are applied:

1. The function at file offset 0x33858 -- the one that paints the
   "boot state: unknown / Your device has loaded a different operating
   system" warning screen together with its orange band -- is replaced by

       00 20    movs r0, #0
       70 47    bx lr

   so it returns immediately and the screen is never drawn.

2. The warning message strings in 0x67910..0x67b3c are blanked to spaces,
   so no warning text can appear even if another code path reaches them.
   The "%x %x %x %x %x %x %x %x\\n" format string at 0x679ac is kept intact
   (it is used by unrelated code in the same block).

The result is byte-for-byte the image that was flashed (BROM, `mtk.py w lk`)
and verified booting on the reference unit:

    SHA-256 CF2E62EFC95F82FE43F58A9D8D9303BDFC9DE039E6B50243758C309F3074C607

Usage:
    python build-lk-nowarn.py [stock/lk.img] [lk-nowarn.img]
"""

from __future__ import annotations

import argparse
import hashlib
import sys
from pathlib import Path

# File offsets inside the 1 MiB lk partition image (load base 0x4473D000).
FUNCTION = 0x33858
TEXT_START, TEXT_END = 0x67910, 0x67B3D  # exclusive
KEEP_START, KEEP_END = 0x679AC, 0x679C5  # "%x %x ..." format string
EARLY_RETURN = bytes([0x00, 0x20, 0x70, 0x47])  # movs r0,#0 ; bx lr

EXPECTED_SIZE = 1024 * 1024
EXPECTED_SHA = "CF2E62EFC95F82FE43F58A9D8D9303BDFC9DE039E6B50243758C309F3074C607"


def build(stock: bytes) -> bytes:
    if len(stock) != EXPECTED_SIZE:
        sys.exit("unexpected size %d (expected %d)" % (len(stock), EXPECTED_SIZE))

    data = bytearray(stock)
    for i in range(TEXT_START, TEXT_END):
        if KEEP_START <= i < KEEP_END:
            continue
        if 0x21 <= data[i] <= 0x7E:
            data[i] = 0x20
    data[FUNCTION:FUNCTION + 4] = EARLY_RETURN
    return bytes(data)


def main() -> None:
    here = Path(__file__).resolve().parent
    ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    ap.add_argument("stock", nargs="?", default=str(here.parent / "stock" / "lk.img"))
    ap.add_argument("out", nargs="?", default=str(here / "lk-nowarn.img"))
    args = ap.parse_args()

    stock = Path(args.stock).read_bytes()
    patched = build(stock)
    Path(args.out).write_bytes(patched)

    sha = hashlib.sha256(patched).hexdigest().upper()
    print("wrote %s (%d bytes)" % (args.out, len(patched)))
    print("sha256 %s" % sha)
    if sha != EXPECTED_SHA:
        print("WARNING: hash differs from the verified image:", file=sys.stderr)
        print("         expected %s" % EXPECTED_SHA, file=sys.stderr)
        sys.exit(1)
    print("matches the verified lk-nowarn image.")


if __name__ == "__main__":
    main()
