# Off-mode charging screen (Samsung One UI 6 style)

Replaces the stock AOSP `charger` on the **PBTAB100-2G4** with a portrait,
Samsung One UI 6 style charging screen. It draws a large green ring filled to
the exact live battery percentage, shows the percentage in the centre and an
estimated **time-to-full** below it, then sleeps to black and wakes on the
Power button.

![preview](preview.png)

## Why this exists

The stock charger draws a landscape battery into the raw 1024x600 framebuffer
(so it is sideways in portrait) and then calls `blank_screen(true)`
(`FBIOBLANK` / `FB_BLANK_POWERDOWN`) without turning the backlight off. On this
panel that leaves a **white/grey lit screen** instead of a black one.

This package is self-contained:

* no compiler or NDK is needed on the device or the host;
* frames are pre-rendered on the PC and written straight to
  `/dev/graphics/fb0`;
* the script controls the backlight itself, so "off" is really black.

## What it does

| Action | Result |
|---|---|
| Plug in while powered off | Portrait charging ring, live % + time-to-full |
| No activity for 15 s | Screen goes fully black (backlight off) |
| Short **Power** press | Wakes the screen for another 15 s |
| Short **Power** press while lit | Turns the screen off |
| Hold **Power** ~3 s | Boots Android |
| **Volume Up/Down** | Flips rotation (cw <-> ccw), saved to `/vendor/pbtab/config` |
| Unplug cable | Screen off, then power off after 15 s |

The percentage is the real fuel-gauge value (`/sys/class/power_supply/battery/capacity`),
read every second. The **time-to-full** line is an estimate baked into each
level frame from the pack capacity (`charge_full` = 2946 mAh) and an assumed
bulk charge current (`--charge-ma`, default 1500 mA). It therefore updates as
the percentage rises; raise `--charge-ma` for a faster charger or lower it for
a slower one.

## Install

The tablet must be booted with USB debugging enabled and `adb root` working.

```bat
install-charger.bat
```

This writes **only** to the writable `/vendor` partition:

| Path | Purpose |
|---|---|
| `/vendor/pbtab/frames/{cw,ccw}/*.raw.gz` | pre-rotated frames |
| `/vendor/pbtab/pocketcharger.sh` | the charger script |
| `/vendor/pbtab/config` | saved rotation (`cw` or `ccw`) |
| `/vendor/etc/init/pocketcharger.rc` | init hook (class `gsicharger`) |

## Uninstall

```bat
uninstall-charger.bat
```

Removes the files above; the stock charger handles off-mode charging again.

## Rebuilding the frames

Frames are **not** committed (they are ~12 MiB and fully reproducible). The
installer regenerates them if `build/frames` is missing.

```bat
cd charger
python build_frames.py --out build\frames --step 2 --pulses 2 ^
    --rotations cw,ccw --charge-ma 1500 --preview preview.png
```

Preview only (no frames):

```bat
python build_frames.py --preview preview.png --level 62
python build_frames.py --sheet sheet.png --levels 20,62,95
```

Verify the generated frames (byte size, buffer bands identical, R==B safety,
pixel-perfect portrait recovery):

```bat
python verify_frames.py
```

## How the frames fit the panel

* Design canvas is **600x1024 portrait**; the panel framebuffer is
  **1024x600 landscape, 32 bpp**.
* Each frame is rotated into the framebuffer layout (`cw` or `ccw`) and the
  600-row virtual buffer is **replicated three times** (full 1024x1824 =
  7,471,104 bytes), so the image is correct no matter which pan buffer the
  controller is scanning.
* Only colours with **R == B** are used, so a possible red/blue channel swap
  cannot change the appearance.
* `pan` is toggled (`0,600` then `0,0`) after each draw to force a refresh
  when waking from `FB_BLANK_POWERDOWN`.

## Debugging

The script logs to the kernel log and to `/vendor/pbtab/trace` (remounted
writable for the session, survives a forced power-off):

```bat
adb shell "dmesg | grep pocketcharger"
adb shell "cat /vendor/pbtab/trace"
```
