# Unlock-warning-free `lk` (bootloader warning removed)

`lk-nowarn.img` is the stock `lk` partition for the **PBTAB100-2G4** with the orange
"Your device has loaded a different operating system / boot state: unknown" warning screen
removed. It is the exact image that was flashed over BROM and verified booting cleanly on the
reference unit.

| | |
|---|---|
| File | `lk-nowarn.img` (1,048,576 bytes) |
| SHA-256 | `CF2E62EFC95F82FE43F58A9D8D9303BDFC9DE039E6B50243758C309F3074C607` |
| Base | stock `lk.img` `080F2744A14EEE21933603ACFF625DC034EA6B73B66A0088C54BA766E33EF34D` |
| Partition | `lk` (`mmcblk0p22`) |
| Flash method | **BROM only** (`mtk.py w lk`) - an OS `dd` to `lk` is silently discarded |

## What was changed

Only 294 bytes differ from stock, in two places:

| Offset | Stock | Patched | Purpose |
|---|---|---|---|
| `0x33858` | `08 b5 f3 f7 ...` (`push {r3, lr}`) | `00 20 70 47` (`movs r0,#0 ; bx lr`) | the function that paints the warning screen returns immediately |
| `0x67910`-`0x67b3c` | warning text | spaces (`0x20`) | belt-and-braces: no warning string can be printed by any other path |

The early return removes the **whole** screen, including its orange band. The string block is
blanked too, but the `%x %x %x %x %x %x %x %x\n` format string at `0x679ac` is deliberately
left intact - it is shared with unrelated code in the same block.

The patched function disassembles to:

```
44770858:  2000   movs r0, #0
4477085a:  4770   bx   lr
```

## Flash it (BROM)

1. Power the tablet **completely off**.
2. Hold **Power + Volume Up + Volume Down** together.
3. Plug in USB while holding; keep holding 3-5 seconds.
4. Windows shows **MediaTek USB Port**.

```bat
lk\flash-lk-nowarn-brom.bat
```

The script checks the SHA-256 and writes only `lk`:

```bat
python mtk.py w lk lk\lk-nowarn.img
```

If mtkclient asks you to reconnect into BROM mode, repeat steps 1-3.

After a successful write, unplug USB. If the tablet stays in BROM/Preloader, unplug it (it powers
off) and hold **Power** to boot.

On the reference unit `lk` and `lk2` were byte-identical stock copies. Only `lk` is written by the
verified procedure; if your unit ever falls back to `lk2`, flash this image there as well.

## Roll back

```bat
python mtk.py w lk stock\lk.img
```

## Rebuild from stock

`build-lk-nowarn.py` reproduces the image byte-for-byte:

```bat
python lk\build-lk-nowarn.py stock\lk.img lk\lk-nowarn.img
```

It prints the SHA-256 and exits non-zero if the result is not the verified image.

## Warning

`lk` is the bootloader's second stage. A bad or interrupted write can leave the tablet unable to
boot and may require test-point/BROM recovery. Keep the stock image (`stock/lk.img`) and
`backup_stock_20261204\lk.img` at hand. Tested on one PBTAB100-2G4 unit only.
