# Partition map — PBTAB100-2G4 (MT6739)

Read from `/proc/partitions` and `/dev/block/by-name` on the device (Android 12 GSI, stock GPT).
Sizes in the kernel table are in **KiB**. eMMC total: 15,388,672 KiB ≈ 16 GB.

| # | Name | Device node | Size |
|---|---|---|---|
| — | `mmcblk0` (user area) | `/dev/block/mmcblk0` | 15,388,672 KiB (≈16 GB) |
| 1 | `boot_para` | `mmcblk0p1` | 1 MiB |
| 2 | `recovery` | `mmcblk0p2` | 24 MiB |
| 3 | `para` | `mmcblk0p3` | 512 KiB |
| 4 | `expdb` | `mmcblk0p4` | 20 MiB |
| 5 | `frp` | `mmcblk0p5` | 1 MiB |
| 6 | `nvcfg` | `mmcblk0p6` | 8 MiB |
| 7 | `nvdata` | `mmcblk0p7` | 32 MiB |
| 8 | `metadata` | `mmcblk0p8` | 32 MiB |
| 9 | `protect1` | `mmcblk0p9` | 8 MiB |
| 10 | `protect2` | `mmcblk0p10` | 9.47 MiB |
| 11 | `seccfg` | `mmcblk0p11` | 8 MiB |
| 12 | `persist` | `mmcblk0p12` | 48 MiB |
| 13 | `sec1` | `mmcblk0p13` | 2 MiB |
| 14 | `proinfo` | `mmcblk0p14` | 3 MiB |
| 15 | `md1img` | `mmcblk0p15` | 64 MiB |
| 16 | `md1dsp` | `mmcblk0p16` | 16 MiB |
| 17 | `spmfw` | `mmcblk0p17` | 1 MiB |
| 18 | `mcupmfw` | `mmcblk0p18` | 1 MiB |
| 19 | `gz1` | `mmcblk0p19` | 16 MiB |
| 20 | `gz2` | `mmcblk0p20` | 16 MiB |
| 21 | `nvram` | `mmcblk0p21` | 5 MiB |
| 22 | `lk` | `mmcblk0p22` | 1 MiB |
| 23 | `lk2` | `mmcblk0p23` | 1 MiB |
| 24 | `loader_ext1` | `mmcblk0p24` | 64 KiB |
| 25 | `loader_ext2` | `mmcblk0p25` | 64 KiB |
| **26** | **`boot`** | `mmcblk0p26` | **24 MiB** |
| 27 | `logo` | `mmcblk0p27` | 8 MiB |
| 28 | `dtbo` | `mmcblk0p28` | 8 MiB |
| 29 | `tee1` | `mmcblk0p29` | 5 MiB |
| 30 | `tee2` | `mmcblk0p30` | 12.88 MiB |
| **31** | **`vendor`** | `mmcblk0p31` | **552 MiB** |
| **32** | **`system`** | `mmcblk0p32` | **2560 MiB (2.5 GiB)** |
| 33 | `cache` | `mmcblk0p33` | 432 MiB |
| **34** | **`userdata`** | `mmcblk0p34` | **11,358,191 KiB (≈10.83 GiB)** |
| 35 | `flashinfo` | `mmcblk0p35` | 16 MiB |
| — | `mmcblk0boot0` (preloader A) | `/dev/block/mmcblk0boot0` | 4 MiB |
| — | `mmcblk0boot1` (preloader B) | `/dev/block/mmcblk0boot1` | 4 MiB |
| — | `mmcblk0rpmb` | `/dev/block/mmcblk0rpmb` | 4 MiB |

## Notes

* There is **no `vbmeta`** partition and **no `super`** partition. The system is a plain ext4
  image on `mmcblk0p32`, which is why flashing a raw GSI directly with mtkclient works.
* A-only, system-as-root. No `_a` / `_b` suffixes.
* `metadata` holds the FDE key; erasing it together with `userdata` is required when moving
  between ROMs.
* `preloader_a.img` / `preloader_b.img` in this repo are dumps of `mmcblk0boot0` / `mmcblk0boot1`.
  **Do not flash these unless you are recovering a dead preloader** — a bad write can require
  test-point recovery.
* Offsets are not listed because the GPT is the source of truth; mtkclient accepts partition
  names directly.
