#!/usr/bin/env python3
"""Decompress a .gz/.xz GSI and expand Android sparse image to raw ext4.

Usage: python gsi_unpack.py <input.img.gz|.xz> <output.raw.img>
If the decompressed data is not a sparse image, it is written as-is.
"""
import gzip
import lzma
import os
import struct
import sys

SPARSE_MAGIC = 0xED26FF3A
CHUNK_RAW = 0xCAC1
CHUNK_FILL = 0xCAC2
CHUNK_DONT_CARE = 0xCAC3
CHUNK_CRC32 = 0xCAC4


def decompress(src, dst):
    print("decompress: %s -> %s" % (src, dst), flush=True)
    if src.lower().endswith(".xz"):
        opener = lzma.open
    elif src.lower().endswith(".gz"):
        opener = gzip.open
    else:
        raise SystemExit("expected .gz or .xz input")
    with opener(src, "rb") as fin, open(dst, "wb") as fout:
        while True:
            buf = fin.read(4 * 1024 * 1024)
            if not buf:
                break
            fout.write(buf)
    print("decompressed size: %d" % os.path.getsize(dst), flush=True)


def is_sparse(path):
    with open(path, "rb") as f:
        head = f.read(4)
    return len(head) == 4 and struct.unpack("<I", head)[0] == SPARSE_MAGIC


def simg2img(src, dst):
    print("simg2img: %s -> %s" % (src, dst), flush=True)
    with open(src, "rb") as f:
        hdr = f.read(28)
        magic, major, minor, fhsz, chsz, blksz, total_blks, total_chunks, csum = struct.unpack("<IHHHHIIII", hdr)
        if magic != SPARSE_MAGIC:
            raise SystemExit("not a sparse image")
        print("sparse v%d.%d blk=%d total_blks=%d chunks=%d" % (major, minor, blksz, total_blks, total_chunks), flush=True)
        written = 0
        with open(dst, "wb") as out:
            for i in range(total_chunks):
                ch = f.read(chsz)
                if len(ch) < 12:
                    raise SystemExit("truncated chunk header")
                ctype, _res, csz, tsz = struct.unpack("<HHII", ch)
                data_bytes = csz * blksz
                if ctype == CHUNK_RAW:
                    remain = data_bytes
                    while remain:
                        b = f.read(min(remain, 4 * 1024 * 1024))
                        if not b:
                            raise SystemExit("truncated raw chunk")
                        out.write(b)
                        remain -= len(b)
                    written += data_bytes
                elif ctype == CHUNK_FILL:
                    pat = f.read(4)
                    if len(pat) < 4:
                        raise SystemExit("truncated fill chunk")
                    chunk = pat * (min(data_bytes, 4 * 1024 * 1024) // 4)
                    remain = data_bytes
                    while remain:
                        n = min(remain, len(chunk))
                        out.write(chunk[:n])
                        remain -= n
                    written += data_bytes
                elif ctype == CHUNK_DONT_CARE:
                    zeros = b"\x00" * (4 * 1024 * 1024)
                    remain = data_bytes
                    while remain:
                        n = min(remain, len(zeros))
                        out.write(zeros[:n])
                        remain -= n
                    written += data_bytes
                elif ctype == CHUNK_CRC32:
                    skip = tsz - 12
                    if skip > 0:
                        f.seek(skip, os.SEEK_CUR)
                else:
                    raise SystemExit("unknown chunk type 0x%04X" % ctype)
                if (i + 1) % 200 == 0:
                    print("  chunk %d/%d, written %d" % (i + 1, total_chunks, written), flush=True)
        expected = total_blks * blksz
        print("raw written: %d (expected %d)" % (written, expected), flush=True)
        if written != expected:
            raise SystemExit("size mismatch")


def main():
    if len(sys.argv) != 3:
        raise SystemExit(__doc__)
    src = sys.argv[1]
    out = sys.argv[2]
    tmp = out + ".sparse.tmp"
    decompress(src, tmp)
    if is_sparse(tmp):
        simg2img(tmp, out)
        try:
            os.remove(tmp)
        except OSError:
            pass
    else:
        if os.path.exists(out):
            os.remove(out)
        os.replace(tmp, out)
        print("not sparse; wrote raw directly", flush=True)
    print("DONE: %s (%d bytes)" % (out, os.path.getsize(out)), flush=True)


if __name__ == "__main__":
    main()
