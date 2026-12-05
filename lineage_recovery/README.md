# LineageOS Recovery 18.1 - PBTAB100-2G4

Ported **LineageOS Recovery 18.1 (Android 11, 32-bit ARM)** for the Precision Biometric
**PBTAB100-2G4** (MediaTek MT6739 / MT8765WB). It boots on the tablet's **own stock recovery
kernel** (Linux 4.4.146), so panel, touch and storage drivers are the native ones.

> **Verified on real hardware.** Tested on a PBTAB100-2G4 (`PBTAB15724`): upright portrait UI,
> working touch and hardware keys, ADB, read-only mount of `/system`, format tools present.
> Flashing changes **only the `recovery` partition** - Android, boot and userdata are untouched.

## What it is

| Item | Value |
|---|---|
| Recovery | LineageOS Recovery 18.1 (Android 11) |
| Architecture | **armeabi-v7a (32-bit ARM)** - required by the 32-bit stock kernel |
| Donor ramdisk | LineageOS 18.1 for `klte` (Galaxy S5, MSM8974), LineageOS-for-microG build 2026-09-30 |
| Kernel | stock PBTAB100 `recovery` kernel (unchanged) |
| Image format | AOSP boot header **v1**, page **2048**, 24 MiB padded |
| Addresses | kernel `0x40008000`, ramdisk `0x45000000`, tags `0x44000000` |
| Display | 600x1024 portrait via `ro.minui.default_rotation=ROTATION_LEFT` |
| USB / ADB | configfs gadget `18d1:d001`, UDC `musb-hdrc`, `sys.usb.ffs.aio_compat=1`, no ADB key prompt |

## Port details

1. **Ramdisk** from the 32-bit `klte` Lineage Recovery (system-as-root, `/init` -> `/system/bin/init`).
2. **Kernel** replaced with this tablet's stock recovery kernel.
3. **Fstab** replaced with the PBTAB100 map (`/dev/block/platform/bootdevice/by-name/*`).
4. **`init.recovery.mt6739.rc` + `init.recovery.mt8765.rc`** from the stock recovery: configfs USB
   gadget, `sys.usb.ffs.aio_compat=1`, UDC `musb-hdrc`.
5. **Props**: device identity `PBTAB100-2G4`, `ro.hardware=mt6739`, `ro.adb.secure=0`,
   `ro.minui.default_rotation=ROTATION_LEFT`.
6. **Logo assets scaled 512x320 -> 384x240.** The donor logo is sized for a 1080-wide phone; on
   this 600-wide panel the original pushed the touch **back arrow** off the left edge (x = -18).
   At 384 wide the arrow sits at x = 14, y = 80 - fully visible and tappable.
7. Repacked as AOSP header v1 / page 2048 / 24 MiB.

## Files

| File | Purpose |
|---|---|
| `lineage-recovery-18.1-pbtab100-2g4.img` | **Primary** (portrait, rotation LEFT) |
| `lineage-recovery-18.1-pbtab100-2g4-right.img` | Fallback if the primary boots upside-down |
| `flash-lineage-recovery-brom.bat` | Flash the primary image via BROM |
| `flash-lineage-recovery-right-brom.bat` | Flash the RIGHT-rotation variant |
| `restore-twrp-brom.bat` | Restore the TWRP 3.7 port |
| `restore-stock-recovery-brom.bat` | Restore the original stock recovery |
| `SHA256SUMS-lineage-recovery.txt` | Checksums |

### Checksums

```
E8B2E44522FAA016C190E2EA110582809CED404AA04BFE18BC03730DB670C0CD  lineage-recovery-18.1-pbtab100-2g4.img
DFBCA9B112D8B72EAEEF81D385D78DA55312C04D927D0C04A25FD2048AB28222  lineage-recovery-18.1-pbtab100-2g4-right.img
```

## Flashing (BROM)

`fastboot flash` is unreliable on this LK. Use [mtkclient](https://github.com/bkerler/mtkclient):

1. Power the tablet **off** (hold Power ~15 s).
2. Connect the **USB cable to the PC**.
3. Hold **Power + Volume Up + Volume Down together** until Windows detects
   `MediaTek USB Port` (BROM mode).
4. Run `flash-lineage-recovery-brom.bat`, or from the mtkclient folder:
   `python mtk.py w recovery lineage-recovery-18.1-pbtab100-2g4.img`
5. Unplug. Hold **Volume Up + Power** to open the boot-mode menu, use **Volume Up** to select
   **Recovery**, and press **Volume Down** to confirm.

## Using it

Lineage Recovery is touch- and key-driven:

* **Touch**: tap an item to open it; on a submenu tap the **back chevron at the top-left**
  (beside the logo) to return.
* **Keys**: **Volume Up/Down** move the highlight, **Power** selects. On a submenu press
  **Volume Up** past the first item to highlight the back arrow, then **Power** to go back.
* Main menu: *Reboot system now*, *Apply update*, *Factory reset*, *Advanced*.
* **Advanced -> Enable ADB** starts adbd (USB `18d1:d001`); `adb shell` is **root**.
* **Advanced -> View recovery logs** shows `/tmp/recovery.log`.

## Known limitations

* **No FBE decryption.** `/data` (FBE-encrypted GSI userdata) will not mount; it logs
  `Failed to mount /data`. Format/Factory reset still works. Same limitation as the TWRP port.
* **Factory reset confirmation** uses the plain-text fallback (the donor lacks the pre-rendered
  confirmation images) - it works, just without the stylised dialog.
* **Not a source build** - this is a binary port. A device tree + build is the maintainable path.
