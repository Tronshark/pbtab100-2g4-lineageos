#!/usr/bin/env python3
"""Split a large firmware image into GitHub-release-sized parts, or join them back.

GitHub caps a single release asset at 2 GiB. system.img on this device is 2.5 GiB,
so it is published as two parts.

Split:
    python split_release.py split system.img --size-mb 1280
    -> system.img.001, system.img.002, parts.sha256

Join:
    python split_release.py join system.img
    -> reads system.img.001, system.img.002, ... and writes system.img

Join verifies each part's SHA-256 against parts.sha256 when that file is present.
"""

import argparse
import hashlib
import os
import sys

CHUNK = 4 * 1024 * 1024


def sha256_file(path):
    h = hashlib.sha256()
    with open(path, "rb") as f:
        while True:
            b = f.read(CHUNK)
            if not b:
                break
            h.update(b)
    return h.hexdigest()


def split(src, size_mb):
    part_size = size_mb * 1024 * 1024
    lines = []
    n = 0
    with open(src, "rb") as f:
        while True:
            data = f.read(part_size)
            if not data:
                break
            n += 1
            name = "%s.%03d" % (src, n)
            with open(name, "wb") as out:
                out.write(data)
            digest = hashlib.sha256(data).hexdigest()
            lines.append("%s  %s" % (digest, os.path.basename(name)))
            print("wrote %s (%d bytes)" % (name, len(data)))
    if n == 0:
        raise SystemExit("empty input: %s" % src)
    with open("parts.sha256", "w", encoding="ascii", newline="\n") as out:
        out.write("\n".join(lines) + "\n")
    print("wrote parts.sha256 (%d part(s))" % n)


def join(src):
    parts = []
    i = 1
    while True:
        name = "%s.%03d" % (src, i)
        if not os.path.exists(name):
            break
        parts.append(name)
        i += 1
    if not parts:
        raise SystemExit("no parts found for %s" % src)

    expected = {}
    if os.path.exists("parts.sha256"):
        with open("parts.sha256", "r", encoding="ascii") as f:
            for line in f:
                line = line.strip()
                if not line:
                    continue
                digest, name = line.split(None, 1)
                expected[name.lstrip("*")] = digest.lower()

    with open(src, "wb") as out:
        for name in parts:
            print("joining %s" % name)
            with open(name, "rb") as part:
                while True:
                    b = part.read(CHUNK)
                    if not b:
                        break
                    out.write(b)
            if expected:
                got = sha256_file(name)
                if got != expected.get(os.path.basename(name)):
                    raise SystemExit("checksum mismatch: %s" % name)
    print("wrote %s (%d bytes)" % (src, os.path.getsize(src)))
    print("sha256 %s" % sha256_file(src))


def main():
    ap = argparse.ArgumentParser()
    sub = ap.add_subparsers(dest="cmd", required=True)
    sp = sub.add_parser("split")
    sp.add_argument("file")
    sp.add_argument("--size-mb", type=int, default=1280)
    jn = sub.add_parser("join")
    jn.add_argument("file")
    args = ap.parse_args()

    if args.cmd == "split":
        split(args.file, args.size_mb)
    else:
        join(args.file)


if __name__ == "__main__":
    sys.exit(main())
