# TWRP 3.7.0 for the Precision Biometric PBTAB100-2G4 (MT6739 / MT8765WB)

**There is no official TWRP for this tablet.** This is a community **port**: a working,
32-bit ARM TWRP 3.7 that boots on the tablet's own stock kernel. It is published so other
owners of the exact same model can make backups and flash zips.

> **Scope: PBTAB100-2G4 only.** The image contains this tablet's stock recovery kernel, so the
> panel, touch controller and storage drivers are matched to this hardware. Do not flash it on a
> different model.

---

## Download

Everything is in the
[**twrp-3.7.0-pbtab100-2g4 release**](https://github.com/Tronshark/pbtab100-2g4-lineageos/releases/tag/twrp-3.7.0-pbtab100-2g4),
and the primary image is also committed at
[`twrp/twrp-3.7.0-pbtab100-2g4.img`](../twrp/twrp-3.7.0-pbtab100-2g4.img).

| File | Purpose |
|---|---|
| `twrp-3.7.0-pbtab100-2g4.img` | **Primary** image (rotation 270) |
| `twrp-3.7.0-pbtab100-2g4-rot90.img` | Fallback if the primary is upside-down |
| `stock-recovery-pbtab100-2g4.img` | Original stock recovery (rollback) |
| `flash-twrp-pbtab100-2g4.bat` | Flash the primary image via BROM |
| `flash-twrp-pbtab100-2g4-rot90.bat` | Flash the 90-degree fallback |
| `restore-stock-recovery-pbtab100-2g4.bat` | Restore the stock recovery |
| `SHA256SUMS-twrp.txt` | Checksums |

## What it is

| Item | Value |
|---|---|
| TWRP version | 3.7.0 (Android 11 base) |
| Device | Precision Biometric **PBTAB100-2G4** |
| Architecture | **armeabi-v7a (32-bit ARM)** - required, the stock kernel is 32-bit |
| Kernel | stock PBTAB100-2G4 `recovery` kernel, Linux **4.4.146** (unchanged) |
| Image format | AOSP boot header **v1**, page size **2048** |
| Addresses | kernel `0x40008000`, ramdisk `0x45000000`, tags `0x44000000` |
| Target partition | `recovery` (**24 MiB**, 0x1800000) |
| Partition style | classic, non-dynamic (no `super`, no `vbmeta`) |
| Display | 1024x600 panel presented as **600x1024 portrait** |

### How it was built

1. **Kernel** extracted unchanged from this device's stock `recovery.img`, so all hardware
   drivers match.
2. **Ramdisk** from an existing, working **32-bit ARM TWRP 3.7** for the Samsung Galaxy A02
   (`SM-A022M`, MT6739, `armeabi-v7a`) - donor release `twrp-fix1` from
   [`CaioPl4yy/twrp_device_samsung_a02_a022m`](https://github.com/CaioPl4yy/twrp_device_samsung_a02_a022m).
   Every binary in it was verified ELF32 `EM_ARM`; a 64-bit donor (e.g. Lenovo TB-7305X) will
   **not** boot.
3. **Fstab** rebuilt from the tablet's real partition map
   (`/dev/block/platform/bootdevice/by-name/*`).
4. **Repacked** as AOSP header v1 / page 2048 with the stock cmdline and
   `androidboot.hardware=mt6739`, padded to 24 MiB.

### Two device-specific fixes

The first port booted but came up **landscape with dead touch**, and with no ADB:

* **Rotation.** The panel is natively landscape; stock Android presents it as portrait with
  `ro.sf.hwrotation=270`. TWRP does not read that property, but it does read
  **`persist.twrp.rotation`**. Setting it to **270** rotates the UI *and* swaps the input mapping
  to 600x1024, so both the picture and the touch line up.
* **USB/ADB.** The donor set `sys.usb.ffs.aio_compat 0`; this tablet's stock recovery uses `1`.
  With `0`, TWRP's adbd never enumerated. The build sets it to `1`.

---

## Checksums

```
twrp-3.7.0-pbtab100-2g4.img
  size   25165824
  sha256 365675DCE73D599566FF0A8334FE3CB2A0BC9EF0FD7418B5AFB5882765281DA8

twrp-3.7.0-pbtab100-2g4-rot90.img
  size   25165824
  sha256 948FE9BF64CA1A8A7A8592A25FE70A4D1830C690EC15BC14DD5DEA3B1B28213A

stock-recovery-pbtab100-2g4.img
  size   25165824
  sha256 6D6CFCD88A7A110B4CF29E0E3C286B8ADFBCEB751F3DD28FF5D6239AD217526C
```

---

## Flashing

### Use BROM, not fastboot

On this tablet, `fastboot flash recovery` is unreliable: the LK bootloader tries to fetch a
`super` partition that does not exist, then the USB transfer times out. **BROM (`mtkclient`) is
the reliable method** and is what was used here. No Zadig/WinUSB driver replacement is needed.

You need Python and [mtkclient](https://github.com/bkerler/mtkclient).

1. **Power the tablet off** (hold Power ~15 s).
2. Connect the **USB cable to the PC**.
3. Hold **Power + Volume Up + Volume Down together** until Windows shows
   `MediaTek USB Port (COMx)` - that is BROM mode.
4. Set `MTK` to the full path of `mtk.py` (or run the script from your mtkclient folder), then
   run the flash script:

   ```bat
   set MTK=C:\tools\mtkclient\mtk.py
   flash-twrp-pbtab100-2g4.bat
   ```

   Or manually:

   ```bat
   python mtk.py w recovery twrp-3.7.0-pbtab100-2g4.img
   ```

4. Unplug. Hold **Volume Up + Power** to open the boot-mode menu.

### Boot keys

* **Volume Up + Power** opens the boot-mode menu (Recovery / Fastboot / Normal boot).
* In the menu, **Volume Up** moves the arrow and **Volume Down** selects.
* Choose **Recovery** to boot TWRP.
* Bootloader/fastboot: `adb reboot bootloader`.

### Rollback

```bat
python mtk.py w recovery stock-recovery-pbtab100-2g4.img
```

Nothing else is changed by flashing TWRP - Android, boot and userdata are untouched. The stock
recovery image is included in the release, and also lives in the
[stock-20261204 release](https://github.com/Tronshark/pbtab100-2g4-lineageos/releases/tag/stock-20261204).

---

## Tested configuration

* Flashed alongside **LineageOS 18.1 (Android 11) `a64_bvS`** GSI, the recommended daily driver
  for this 2 GB tablet.
* Boots to a **portrait, touch-working TWRP**.
* Backup/flash/restore of boot, recovery and raw partitions works through the usual TWRP UI.

The LineageOS side is unchanged: see the main [README](../README.md) for which GSIs work
(Android 11 / 18.1 and Android 12 / 19.1) and why Android 13 does not.

---

## Known limitations

* **Theme scaling.** The donor theme is 1080x1920 scaled to 600x1024 mdpi. It is usable but not
  pixel-perfect.
* **`/data` encryption.** TWRP crypto is disabled in this port. If your GSI userdata is
  FBE/FDE, `/data` may not mount by default (formatting and raw partition backup still work).
* **Touch calibration.** The image assumes the touch driver reports portrait coordinates (it
  does on this model). If taps are mirrored, try the 90-degree fallback or rebuild from source
  with the appropriate `RECOVERY_TOUCHSCREEN_*` flag.
* **Not a source build.** This is a binary port. A device tree + GitHub Actions build is the path
  to a polished, maintainable release.

---

## Credits

* Stock kernel + partition map: this device's own backup.
* Donor 32-bit TWRP ramdisk:
  [`CaioPl4yy/twrp_device_samsung_a02_a022m`](https://github.com/CaioPl4yy/twrp_device_samsung_a02_a022m)
  (GPL sources there).
* Reference MT6739 tablet tree: `radozea/twrp_device_nuu_T0801LAV2`.
* [mtkclient](https://github.com/bkerler/mtkclient) for BROM flashing.
