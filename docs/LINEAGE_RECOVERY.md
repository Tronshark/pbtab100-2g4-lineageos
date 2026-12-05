# LineageOS Recovery 18.1 for the Precision Biometric PBTAB100-2G4 (MT6739 / MT8765WB)

**There is no official Lineage Recovery for this tablet.** This is a community **port**: a working,
32-bit ARM LineageOS Recovery 18.1 (Android 11) that boots on the tablet's own stock kernel. It is
published so other owners of the exact same model can format, sideload and recover without TWRP.

> **Scope: PBTAB100-2G4 only.** The image contains this tablet's stock recovery kernel, so the
> panel, touch controller and storage drivers are matched to this hardware. Do not flash it on a
> different model.

---

## Download

Everything is in the
[**lineage-recovery-18.1-pbtab100-2g4 release**](https://github.com/Tronshark/pbtab100-2g4-lineageos/releases/tag/lineage-recovery-18.1-pbtab100-2g4),
and the primary image is also committed at
[`lineage_recovery/lineage-recovery-18.1-pbtab100-2g4.img`](../lineage_recovery/lineage-recovery-18.1-pbtab100-2g4.img).

| File | Purpose |
|---|---|
| `lineage-recovery-18.1-pbtab100-2g4.img` | **Primary** image (portrait, rotation LEFT) |
| `lineage-recovery-18.1-pbtab100-2g4-right.img` | Fallback if the primary is upside-down |
| `flash-lineage-recovery-brom.bat` | Flash the primary image via BROM |
| `flash-lineage-recovery-right-brom.bat` | Flash the RIGHT-rotation fallback |
| `restore-twrp-brom.bat` | Restore the TWRP 3.7 port |
| `restore-stock-recovery-brom.bat` | Restore the original stock recovery |
| `SHA256SUMS-lineage-recovery.txt` | Checksums |

## What it is

| Item | Value |
|---|---|
| Recovery | LineageOS Recovery **18.1** (Android 11) |
| Device | Precision Biometric **PBTAB100-2G4** |
| Architecture | **armeabi-v7a (32-bit ARM)** - required, the stock kernel is 32-bit |
| Kernel | stock PBTAB100-2G4 `recovery` kernel, Linux **4.4.146** (unchanged) |
| Image format | AOSP boot header **v1**, page size **2048** |
| Addresses | kernel `0x40008000`, ramdisk `0x45000000`, tags `0x44000000` |
| Target partition | `recovery` (**24 MiB**, 0x1800000) |
| Partition style | classic, non-dynamic (no `super`, no `vbmeta`) |
| Display | 1024x600 panel presented as **600x1024 portrait** |

### How it was built

LineageOS does not publish standalone recovery images for most devices, so the recovery was taken
from **LineageOS-for-microG**, which still hosts per-device recoveries:

1. **Donor ramdisk**: LineageOS 18.1 recovery for the Samsung Galaxy S5 (`klte`, MSM8974),
   build `20260930`, downloaded from `download.lineage.microg.org/klte/`. Verified **ELF32
   `EM_ARM`** for every binary - a 64-bit donor will **not** boot on this 32-bit kernel.
   The ramdisk is **system-as-root** (`/init` -> `/system/bin/init`, `/system/bin/recovery`).
2. **Kernel** extracted unchanged from this device's stock `recovery.img`, so all hardware drivers
   match.
3. **Fstab** replaced with the tablet's real partition map
   (`/dev/block/platform/bootdevice/by-name/*`): `/system`, `/vendor`, `/data`, `/cache`, `/boot`,
   `/recovery`, `/misc`, `/logo`, `/nvram`, plus USB/SD automount.
4. **`init.recovery.mt6739.rc` and `init.recovery.mt8765.rc`** taken from the **stock recovery**,
   because the donor's `init.recovery.qcom.rc` waits on Qualcomm-only paths. They set up the MTK
   configfs USB gadget (UDC `musb-hdrc`) and `sys.usb.ffs.aio_compat=1`.
5. **Props**: device identity `PBTAB100-2G4`, `ro.hardware=mt6739`, `ro.adb.secure=0`,
   `ro.minui.default_rotation=ROTATION_LEFT`.
6. **Repacked** as AOSP header v1 / page 2048 with the stock cmdline and
   `androidboot.hardware=mt6739`, padded to 24 MiB.

### Device-specific fixes

* **Rotation.** The panel is natively landscape and stock Android presents it as portrait with
  `ro.sf.hwrotation=270`. Minui reads **`ro.minui.default_rotation`**; `ROTATION_LEFT` maps to the
  same direction as TWRP's working `persist.twrp.rotation=270`, so the UI and the touch mapping
  are both portrait 600x1024.
* **USB/ADB.** The stock MTK init sets `sys.usb.ffs.aio_compat=1`; without it adbd never
  enumerates. The port keeps it and uses UDC `musb-hdrc`.
* **Back arrow on a small screen (v2).** The donor logo is **512x320**, sized for a 1080-wide
  phone. On this **600-wide** portrait panel, recovery derives the touch back-arrow position from
  the logo width, so the arrow landed at **x = -18** - almost entirely off the left edge (its hit
  box too), leaving no way back from a submenu by touch. The port ships **384x240** logo assets, so
  the back chevron is drawn at **x = 14, y = 80**, fully visible beside the logo.

---

## Checksums

```
lineage-recovery-18.1-pbtab100-2g4.img
  size   25165824
  sha256 E8B2E44522FAA016C190E2EA110582809CED404AA04BFE18BC03730DB670C0CD

lineage-recovery-18.1-pbtab100-2g4-right.img
  size   25165824
  sha256 DFBCA9B112D8B72EAEEF81D385D78DA55312C04D927D0C04A25FD2048AB28222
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
   flash-lineage-recovery-brom.bat
   ```

   Or manually:

   ```bat
   python mtk.py w recovery lineage-recovery-18.1-pbtab100-2g4.img
   ```

5. Unplug. Hold **Volume Up + Power** to open the boot-mode menu.

### Boot keys

* **Volume Up + Power** opens the boot-mode menu (Recovery / Fastboot / Normal boot).
* In the menu, **Volume Up** moves the arrow and **Volume Down** selects.
* Choose **Recovery** to boot Lineage Recovery.
* Bootloader/fastboot: `adb reboot bootloader`.

### Using it

* **Touch**: tap an item to open it; on a submenu tap the **back chevron at the top-left**
  (beside the logo) to return.
* **Keys**: **Volume Up/Down** move the highlight, **Power** selects. On a submenu press
  **Volume Up** past the first item to highlight the back arrow, then **Power** to go back.
* Main menu: *Reboot system now*, *Apply update*, *Factory reset*, *Advanced*.
* **Advanced -> Enable ADB** starts adbd (USB `18d1:d001`); `adb shell` is **root**.
* **Advanced -> View recovery logs** shows `/tmp/recovery.log`.

### Rollback

```bat
python mtk.py w recovery stock-recovery-pbtab100-2g4.img   :: back to stock
python mtk.py w recovery twrp-3.7.0-pbtab100-2g4.img       :: back to TWRP
```

Nothing else is changed by flashing Lineage Recovery - Android, boot and userdata are untouched.
The stock recovery image is included in the release, and also lives in the
[stock-20261204 release](https://github.com/Tronshark/pbtab100-2g4-lineageos/releases/tag/stock-20261204).

---

## Tested configuration

* Booted on a real **PBTAB100-2G4** (`PBTAB15724`), alongside **LineageOS 18.1 (Android 11)
  `a64_bvS`** GSI.
* Upright **portrait** UI, working **touch** and hardware keys.
* **ADB root** works (`adb shell` -> `uid=0`), `ro.product.device=PBTAB100-2G4`.
* `/system` mounts read-only from the fstab; all 36 `by-name` partitions resolve.
* Format tools present: `mke2fs`, `make_f2fs`, `e2fsdroid`.

The LineageOS side is unchanged: see the main [README](../README.md) for which GSIs work
(Android 11 / 18.1 and Android 12 / 19.1) and why Android 13 does not.

---

## Known limitations

* **No FBE decryption.** `/data` (FBE-encrypted GSI userdata) will not mount - the log shows
  `Failed to mount /data: Invalid argument`. Format/Factory reset still works. Same limitation as
  the TWRP port.
* **Factory reset confirmation** uses the plain-text fallback because the donor lacks the
  pre-rendered confirmation images. It works, just without the stylised dialog.
* **`e2fsck` is absent** from the donor ramdisk, so recovery skips the pre-mount fsck (it still
  formats with `mke2fs`/`make_f2fs`).
* **Not a source build.** This is a binary port. A device tree + GitHub Actions build is the path
  to a polished, maintainable release.

---

## Credits

* Stock kernel + partition map: this device's own backup.
* Donor 32-bit Lineage Recovery ramdisk: **LineageOS-for-microG** `klte` build `20260930`
  (GPL sources at [LineageOS/android_bootable_recovery](https://github.com/LineageOS/android_bootable_recovery)).
* [mtkclient](https://github.com/bkerler/mtkclient) for BROM flashing.
