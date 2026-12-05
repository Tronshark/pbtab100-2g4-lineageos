# Custom boot splash (MediaTek `logo` partition)

`logo_rockstar.img` replaces the four boot-splash frames of the stock `logo` partition with a
single centered image, while keeping the container layout and every charging-animation slot
untouched. It is the exact image that was flashed over BROM and verified on the reference unit.

| | |
|---|---|
| Image | `logo_rockstar.img` (8,388,608 bytes) |
| SHA-256 | `CA126EDB27F9EC4173DB578F209DAF7EAC75C92D0325A0E0943E5765A848220E` |
| Source art | `logo_rockstar.png` (600x1024) |
| Preview | `logo_rockstar_preview.png` (decoded from slot 0) |
| Stock base | `../stock/logo.img` `AD9D015165ABD72B2851F5454604D07003ECE26885A91BF30B4292498FEA2634` |
| Partition | `logo` (`mmcblk0p27`), 8 MiB |

## Container format

The image is a `logo.bin`-style container with a 42-entry slot table:

```
0x200   uint32 count        = 42
0x204   uint32 size_field   = 0xe53ad
0x208   uint32 offsets[42]  (relative to 0x200; offsets[0] = 0xb0)
0x2b0   slot data, each slot a zlib stream
0xe55b0 certificate, magic 88 16 88 58
```

* Slots **0-3** are the four boot-splash frames (`600x1024x4` raw each).
* Slots **4-41** are the charging animation and misc images; they are kept byte-for-byte.
* `count` and `size_field` are unchanged, so the certificate stays at `0xe55b0` and LK finds it.

This build puts four copies of the new frame in slots 0-3 (the stock frames are four different
stages of the same splash, so a static logo needs no animation).

## Pixel format (confirmed on hardware)

* Stored **portrait 600x1024**, byte order **B, G, R, A**.
* The panel is native 1024x600, so the image appears rotated on screen.
* Proof: decoding stock slot 0 and cross-correlating it against a real framebuffer capture gives
  >0.95 correlation per channel in B/G/R order. An RGBA build would swap red and blue (orange
  artwork would come out blue).
* Alpha is stored as `0xff`; the splash is opaque.

## Why 6 bits per channel

The slot area is ~917 KB for all 42 slots. One full 8-bit frame compresses to ~482 KB, so four
copies (~1.9 MB) do not fit.

| Bits | Compressed frame | 4 frames | Fits |
|---|---|---|---|
| 8 | ~482 KB | ~1.9 MB | no |
| **6** | **131,068 B** | **524,272 B** | **yes** |
| 5 | 71,797 B | 287,188 B | yes |
| 4 | 40,967 B | 163,868 B | yes |

6 bits keeps gradients smooth and leaves ~41 KB of headroom. 5 or 4 bits also work via
`--bits`.

## Flash it (BROM)

1. Power the tablet **completely off**.
2. Hold **Power + Volume Up + Volume Down** together.
3. Plug in USB while holding; keep holding 3-5 seconds.
4. Windows shows **MediaTek USB Port**.

```bat
logo\flash-logo-brom.bat
```

The script verifies the SHA-256 and writes only `logo`:

```bat
python mtk.py w logo logo\logo_rockstar.img
```

Then unplug USB and hold **Power** to boot. The new splash should appear as soon as LK starts.

## Roll back

```bat
python mtk.py w logo stock\logo.img
```

The stock splash returns immediately; no data is affected.

## Rebuild / use your own art

```bat
python logo\build_logo.py --png my_splash.png --out my_logo.img
python logo\build_logo.py --stock other_logo.img --bits 5
```

Defaults reproduce `logo_rockstar.img` exactly (the script checks the reference hash). Any
600x1024 image works; other sizes are resized to 600x1024 with Lanczos.

## Notes

* This only affects the boot splash; it does not change boot behaviour or the lock state.
* The Rockstar name and logo are trademarks of their owner. The image is included as a personal
  splash example; replace it with your own artwork if you redistribute this repo.
