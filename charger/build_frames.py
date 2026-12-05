"""Generate the Samsung One UI 6 style off-mode charging frames for the
PBTAB100-2G4.

Design canvas is 600x1024 (portrait), matching how the panel is viewed.  The
real panel framebuffer is 1024x600 (landscape, 32bpp RGBX); frames are rotated
into that layout and replicated across the driver's three virtual buffers, so
it does not matter which buffer the display controller is scanning.

The look mimics Samsung's classic powered-off charging screen: pure black, a
large circular ring that fills with green up to the current charge, the exact
battery percentage in the centre, a "Charging" label, and an estimated
"X h YY min to full" line underneath.

The percentage is the real fuel-gauge value (the charger reads battery
capacity live).  The time-to-full line is a calculated estimate baked into the
frame for each charge level, derived from the pack capacity and an assumed
bulk charge current (see --charge-ma).  It therefore updates as the percentage
rises.

Only colours with R == B are used (green / white / grey), so a possible R<->B
channel swap cannot change the appearance.

Usage:
    python build_frames.py --out build/frames
    python build_frames.py --out build/frames --preview build/preview.png
    python build_frames.py --sheet build/sheet.png --levels 20,62,95
"""

import argparse
import gzip
import math
import os

from PIL import Image, ImageDraw, ImageFont

W, H = 600, 1024
FB_W, FB_H = 1024, 600
BANDS = 3
VIRT_H = FB_H * BANDS + 24  # 1824 rows, matches /sys/class/graphics/fb0/virtual_size

FONT_DIR = r"C:\Windows\Fonts"
FONT_BOLD = [
    os.path.join(FONT_DIR, "segoeuib.ttf"),
    os.path.join(FONT_DIR, "arialbd.ttf"),
    "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf",
]
FONT_REGULAR = [
    os.path.join(FONT_DIR, "segoeui.ttf"),
    "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf",
]

BLACK = (0, 0, 0)
# All colours keep R == B so an R<->B channel swap cannot change the result.
TRACK = (40, 40, 40)
GREEN = (52, 199, 52)        # base charging green
GREEN_HI = (86, 226, 86)     # brighter "breathing" pulse
WHITE = (240, 240, 240)
TEXT_DIM = (168, 168, 168)

# ring geometry (portrait canvas)
CX, CY = 300, 435
R_OUT = 228                  # centre-line radius of the ring
RING_W = 20                  # ring thickness

# pack model for the time-to-full estimate
CAP_MAH = 2946.0             # charge_full = 2,946,000 uAh
TAPER_START = 85.0           # % where constant-current becomes constant-voltage


def _load(cands, size):
    for path in cands:
        if os.path.exists(path):
            return ImageFont.truetype(path, size)
    raise SystemExit("no TTF font found; edit FONT_* candidates")


def font_bold(size):
    return _load(FONT_BOLD, size)


def font_regular(size):
    return _load(FONT_REGULAR, size)


def centered_text(draw, text, cx, cy, fnt, fill):
    box = draw.textbbox((0, 0), text, font=fnt)
    tw = box[2] - box[0]
    th = box[3] - box[1]
    draw.text((cx - tw / 2 - box[0], cy - th / 2 - box[1]), text, font=fnt, fill=fill)


def minutes_to_full(level, rate_ma):
    """Crude but monotonic charge-time estimate (minutes).

    Constant-current up to TAPER_START, then a slower constant-voltage taper.
    """
    level = max(0, min(100, level))
    if level >= 100:
        return 0.0
    if rate_ma <= 0:
        return 0.0
    # time the last 15% (CV taper) takes; treat it as ~2x slower than CC
    taper_min = (CAP_MAH * (100.0 - TAPER_START) / 100.0) / rate_ma * 60.0 * 2.0
    if level >= TAPER_START:
        return taper_min * (100.0 - level) / (100.0 - TAPER_START)
    cc_min = (CAP_MAH * (TAPER_START - level) / 100.0) / rate_ma * 60.0
    return taper_min + cc_min


def fmt_time(level, rate_ma):
    m = int(round(minutes_to_full(level, rate_ma)))
    if m <= 0:
        return "Fully charged"
    if m < 60:
        return "%d min to full" % m
    return "%d h %02d min to full" % (m // 60, m % 60)


def _pt(cx, cy, r, deg):
    a = math.radians(deg)
    return (cx + r * math.cos(a), cy + r * math.sin(a))


def stamp_ring(d, cx, cy, r, thickness, color, start_deg, sweep_deg, step=1.0):
    """Draw a thick rounded arc by stamping filled circles along the path."""
    rad = thickness / 2.0
    n = max(1, int(abs(sweep_deg) / step))
    for i in range(n + 1):
        deg = start_deg + sweep_deg * (i / float(n))
        x, y = _pt(cx, cy, r, deg)
        d.ellipse([x - rad, y - rad, x + rad, y + rad], fill=color)


def render(level, pulse=0, rate_ma=1500.0):
    level = max(0, min(100, int(level)))
    pulse = 1 if pulse else 0
    frac = level / 100.0
    green = GREEN_HI if pulse else GREEN

    img = Image.new("RGB", (W, H), BLACK)
    d = ImageDraw.Draw(img)

    # soft glow behind the ring on the bright pulse
    if pulse:
        glow = Image.new("RGBA", (W, H), (0, 0, 0, 0))
        gd = ImageDraw.Draw(glow)
        stamp_ring(gd, CX, CY, R_OUT, RING_W + 16,
                   (green[0], green[1], green[2], 60), 270, 360 * frac, step=2.0)
        img = Image.alpha_composite(img.convert("RGBA"), glow).convert("RGB")
        d = ImageDraw.Draw(img)

    # full track ring
    stamp_ring(d, CX, CY, R_OUT, RING_W, TRACK, 0, 360, step=3.0)

    # green progress arc, starting at the top and going clockwise
    if frac > 0:
        strip = max(1.0, 360.0 * frac)
        end_deg = 270.0 + 360.0 * frac
        stamp_ring(d, CX, CY, R_OUT, RING_W, green, 270, 360 * frac, step=1.0)
        # rounded end caps
        rad = RING_W / 2.0
        x, y = _pt(CX, CY, R_OUT, 270)
        d.ellipse([x - rad, y - rad, x + rad, y + rad], fill=green)
        x, y = _pt(CX, CY, R_OUT, end_deg)
        d.ellipse([x - rad, y - rad, x + rad, y + rad], fill=green)

    # centre text
    centered_text(d, "%d%%" % level, CX, CY - 40, font_bold(150), WHITE)
    centered_text(d, "Charging", CX, CY + 62, font_bold(36), green)

    # time-to-full estimate below the ring
    centered_text(d, fmt_time(level, rate_ma), CX, 735, font_regular(40), WHITE)

    return img


def to_fb_raw(img, rotation):
    if rotation == "cw":
        rot = img.rotate(-90, expand=True)       # 90 deg clockwise
    elif rotation == "ccw":
        rot = img.rotate(90, expand=True)        # 90 deg counter-clockwise
    elif rotation == "none":
        rot = img
    else:
        raise SystemExit("bad rotation %r" % rotation)

    band = rot.convert("RGBA").tobytes()
    assert len(band) == FB_W * FB_H * 4, len(band)
    data = band * BANDS
    pad_rows = VIRT_H - FB_H * BANDS
    if pad_rows:
        data += b"\x00" * (pad_rows * FB_W * 4)
    assert len(data) == FB_W * VIRT_H * 4, len(data)
    return data


def make_sheet(path, levels, rate_ma):
    gap = 20
    sheet = Image.new("RGB", (W * len(levels) + gap * (len(levels) - 1), H),
                      (18, 18, 18))
    for i, lv in enumerate(levels):
        sheet.paste(render(lv, 0, rate_ma), (i * (W + gap), 0))
    os.makedirs(os.path.dirname(os.path.abspath(path)), exist_ok=True)
    sheet.save(path)
    return sheet


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--out", default=None)
    ap.add_argument("--step", type=int, default=2)
    ap.add_argument("--pulses", type=int, default=2)
    ap.add_argument("--rotations", default="cw,ccw")
    ap.add_argument("--level", type=int, default=62)
    ap.add_argument("--pulse", type=int, default=0)
    ap.add_argument("--charge-ma", type=float, default=1500.0)
    ap.add_argument("--preview", default=None)
    ap.add_argument("--sheet", default=None)
    ap.add_argument("--levels", default="20,62,95")
    args = ap.parse_args()

    if args.sheet:
        lv = [int(x) for x in args.levels.split(",") if x.strip()]
        make_sheet(args.sheet, lv, args.charge_ma)
        print("wrote", args.sheet)

    if args.preview:
        os.makedirs(os.path.dirname(os.path.abspath(args.preview)), exist_ok=True)
        render(args.level, args.pulse, args.charge_ma).save(args.preview)
        print("wrote", args.preview)

    if not args.out:
        return

    levels = list(range(0, 101, args.step))
    if levels[-1] != 100:
        levels.append(100)

    total = 0
    count = 0
    for rot in args.rotations.split(","):
        d = os.path.join(args.out, rot)
        os.makedirs(d, exist_ok=True)
        for lvl in levels:
            for p in range(args.pulses):
                raw = to_fb_raw(render(lvl, p, args.charge_ma), rot)
                path = os.path.join(d, "%03d_%d.raw.gz" % (lvl, p))
                with gzip.open(path, "wb", compresslevel=9) as f:
                    f.write(raw)
                total += os.path.getsize(path)
                count += 1

    print("levels=%d pulses=%d rotations=%s charge_ma=%s"
          % (len(levels), args.pulses, args.rotations, args.charge_ma))
    print("files=%d total=%.1f MiB avg=%.1f KiB"
          % (count, total / 1048576.0, total / 1024.0 / count))


if __name__ == "__main__":
    main()
