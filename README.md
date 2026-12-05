# Precision Biometric PBTAB100-2G4 — LineageOS 18.1 / 19.1 GSI (Android 11 / 12)

Community notes, stock partition images and flashing scripts for the **Precision Biometric
PBTAB100-2G4** tablet (MediaTek MT8765WB / MT6739, 2 GB RAM, 16 GB eMMC, Android 9 stock).

This tablet has **no official LineageOS support** and almost no documentation online. It does,
however, expose a fully working **Project Treble** vendor interface (VNDK 28), so it can run a
**Generic System Image (GSI)**. I tested several and found a configuration that boots and works
as a daily driver.

> **Tested and working: LineageOS 19.1 (Android 12) `a64_bvN` and LineageOS 18.1 (Android 11)
> `a64_bvS` GSIs by Andy Yan.**
> Android 13+ does **not** boot on this device (see [Why Android 13 fails](#why-android-13-fails)).
> On 2 GB of RAM, **Android 11 (18.1) is the smoother daily driver** once the
> [performance tuning](#performance-tuning-2-gb-ram) below is applied.

> **Stock firmware download:** all flashable stock images (boot, recovery, dtbo, logo, lk,
> preloaders, modem firmware, **system**, **vendor**) are attached to the
> [**stock-20261204 release**](https://github.com/Tronshark/pbtab100-2g4-lineageos/releases/tag/stock-20261204)
> (~1.1 GB, gzip + split). See [`docs/FULL_DUMP.md`](docs/FULL_DUMP.md) for hashes and restore steps.
>
> **Custom recovery:** two working ports for the PBTAB100-2G4 are published:
> **TWRP 3.7.0** in the
> [**twrp-3.7.0-pbtab100-2g4 release**](https://github.com/Tronshark/pbtab100-2g4-lineageos/releases/tag/twrp-3.7.0-pbtab100-2g4)
> ([`twrp/`](twrp/), see [`docs/TWRP.md`](docs/TWRP.md)), and
> **LineageOS Recovery 18.1** in the
> [**lineage-recovery-18.1-pbtab100-2g4 release**](https://github.com/Tronshark/pbtab100-2g4-lineageos/releases/tag/lineage-recovery-18.1-pbtab100-2g4)
> ([`lineage_recovery/`](lineage_recovery/), see [`docs/LINEAGE_RECOVERY.md`](docs/LINEAGE_RECOVERY.md)).

---

## Device facts (read from the stock firmware)

| Item | Value |
|---|---|
| Marketing model | Precision Biometric **PBTAB100-2G4** |
| Vendor-internal model | Lenovo Tab M7 (`ro.product.vendor.model`) |
| Board / platform | `tb8765ap1_bsp` / MediaTek **MT6739** (MT8765WB family) |
| SoC | 64-bit quad-core ARM Cortex-A53, **running a 32-bit Android userspace** |
| RAM | 2 GB (MemTotal ≈ 1.86 GiB) |
| Storage | 16 GB eMMC (`mmcblk0` = 15,388,672 KiB) |
| Display | 600 × 1024, 160 dpi |
| Stock OS | Android 9 Pie — `PPR1.180610.011` / build date 2022-10-22 |
| Stock security patch | 2022-10-05 |
| Kernel | 4.4.146 (armv7l), built 2022-10-22 |
| ABI | `armeabi-v7a` (32-bit only userspace, 64-bit binder) |
| Treble | **Enabled**, VNDK **28** (full, not lite) |
| Partition layout | A-only, system-as-root, **no `vbmeta`**, **non-dynamic** (no `super`) |
| Encryption | Full-disk encryption (FDE) — `forcefdeorfbe` + `metadata` partition |

The vendor build string is
`PrecisionBiometric/PBTAB100-2G4/PBTAB100-2G4:9/PPR1.180610.011/20221022:user/release-keys`.
It is a rebadged Lenovo Tab M7-class device, which is why Lenovo vendor files appear in its
`vendor` partition.

---

## Compatibility

| Android | LineageOS | GSI variant | Result |
|---|---|---|---|
| 9 | 16.0 | `a64_bvN` | Boots (used as fallback) |
| 10 | 17.1 | `a64_bvS` | Expected to work (same Treble family, not tested here) |
| 11 | 18.1 | `a64_bvS` | **Tested — boots; lightest and smoothest of the three** |
| **12** | **19.1** | **`a64_bvN`** | **Tested — boots, camera, Wi-Fi, storage, Bluetooth OK** |
| 13 | 20.0 | `a64_bvN` | **Does not boot** — boot loop (FDE removed in Android 13) |
| 14 | 21.x | `a64_bvN` | Not attempted (same FDE limitation as 13) |

Android 11 (18.1) and 12 (19.1) both boot on the same `system`-only flash. Day to day, **Android 11
is noticeably lighter**: the system itself uses less RAM, and `a64_bvS` allows `adb root`, which is
what makes the [performance tuning](#performance-tuning-2-gb-ram) possible. Android 12 is the
newest release that still supports this vendor's FDE, but it is heavier on 2 GB.

### Which GSI family, exactly?

* **`a64`** — 32-bit ARM userspace with 64-bit binder. **This is the one.** The stock kernel is
  armv7l and the shipped Android userspace is 32-bit only.
* **`arm`** — 32-bit userspace *and* 32-bit binder. Usually also boots, but `a64` matches better.
* **`64`** — arm64 userspace. **Will not boot** — the device has no 32/64-bit dual userspace and
  the stock kernel exposes only the 32-bit personality to Android.
* **`vndklite`** — not needed. This vendor ships a **full** VNDK 28, so use the **standard** image.
* **`bvN`** — vanilla, no GApps, no built-in superuser. Recommended for 2 GB RAM.
* **`bvS`** — vanilla + optional superuser toggle (used by the Android 10/11 builds above).
* **`bgN`** — includes GApps; exists for 19.1 but heavier, and not needed.

### Why Android 13 fails

The stock `vendor` fstab mounts `/data` with `forcefdeorfbe=…/metadata` (classic full-disk
encryption). Android 13 removed FDE support entirely; its `vold` refuses the flag, `/data` never
mounts, and the system boot-loops. Android 12 is the **last** release that still speaks FDE,
which makes 19.1 the practical ceiling for this tablet without a custom vendor image.

---

## What you need

1. The tablet (obviously), a USB **data** cable.
2. A Windows/Linux PC with Python and [mtkclient](https://github.com/bkerler/mtkclient).
   No Zadig/WinUSB driver replacement is required for this model — the MediaTek preloader
   port works with the stock Windows driver.
3. A raw GSI system image. Download
   `lineage-19.1-20250606-UNOFFICIAL-a64_bvN.img.gz` from
   [Andy Yan's SourceForge project](https://sourceforge.net/projects/andyyan-gsi/files/lineage-19.x/)
   and decompress/convert it (`.gz` → optional Android sparse → raw ext4) with
   [`gsi_unpack.py`](scripts/gsi_unpack.py).
4. This repo's `stock/boot.img` etc., in case you need to go back.

### Verified image checksums

```
lineage-19.1-20250606-UNOFFICIAL-a64_bvN.img.gz
  size   722681913
  sha256 C18973FE81EE93B816C113EAC324B723505ABAD7953FC83B72A9D0D0EA8159C3
  md5    604A15B66958C51F4BE74BB852D569A2

lineage-19.1-20250606-UNOFFICIAL-a64_bvN.raw.img   (after decompress + unsparse)
  size   1543389184
  sha256 DD1E0023D3683CA3EE41FC688D5FFBB6384064833AD9AAEEFCF9975443536A65
  md5    AB969205B444757E52D1AAEC5635948D
```

---

## Flashing (system-only, keeps stock boot/vendor)

This is the exact procedure used. It **wipes user data** — back up anything you care about first.

1. **Power the tablet off.**
2. Plug the USB cable into the PC. Windows may enumerate a `MediaTek USB Port`
   (`VID_0E8D&PID_0003`) for a few seconds on its own. If it doesn't, hold
   **Power + Vol+ + Vol− together** (all three) until Windows detects the `MediaTek USB Port`
   — that is BROM/preloader mode.
3. From the mtkclient directory, write the raw system image and wipe the encryption metadata:

   ```bat
   python mtk.py w system path\to\lineage-19.1-...-a64_bvN.raw.img
   python mtk.py e metadata,userdata,cache,frp
   ```

   Or, on Windows, just run [`scripts/flash_gsi.bat`](scripts/flash_gsi.bat).
4. Reset the device and boot:

   ```bat
   python mtk.py reset
   ```

   Unplug, then hold **Power** for 10–15 seconds.
5. First boot takes **3–6 minutes**. Don't panic at the long black screen.

> Do **not** flash `boot`, `vendor`, `preloader` or `lk` to install a GSI. Only `system` changes.
> Keeping the stock boot image is what makes the stock vendor HALs (camera, Wi-Fi, sensors)
> keep working.

### After first boot (recommended)

```bash
adb shell wm density 200      # removes the Android 12L taskbar (600dp → 480dp)
adb shell settings put secure navigation_mode 2   # built-in gesture navigation
```

The tablet panel is 600×1024 at 160 dpi. Android 12L shows a taskbar when the smallest width is
≥ 600dp; an override density of 200 (or anything ≥ ~171) drops it below that threshold.

---

## Performance tuning (2 GB RAM)

The stock storage and power defaults are tuned for battery life, not responsiveness. These small,
root-only changes made **LineageOS 18.1 (Android 11)** feel smooth on this tablet; they are fully
reversible and do not touch `system` or `boot`.

| Setting | Stock | Tuned | Why |
|---|---|---|---|
| eMMC I/O scheduler | `cfq` | `noop` | no queue reordering on a single slow device |
| Read-ahead (`mmcblk0` **and** `dm-0`) | 128 KB | 1024 KB | fewer, larger reads from eMMC |
| CPU governor | `schedplus` | `interactive` | less aggressive idle/ramp cycling |
| Animations | 1.0× | 0.5× | perceived responsiveness |
| Background Wi-Fi/BLE scanning | on | off | avoids radio churn and wakeups |

> `adb root` is required. It works on the 18.1 `a64_bvS` image; on 19.1 `a64_bvN` the GSI refuses
> it, so apply these on Android 11.

### One-click

[`scripts/tune_performance.bat`](scripts/tune_performance.bat) — requires `adb` in `PATH` and USB
debugging enabled:

```bat
scripts\tune_performance.bat
```

### Manual (persistent)

The I/O scheduler already has a LineageOS init hook, so it only needs a persistent property:

```bash
adb root
adb shell setprop persist.sys.io.scheduler noop
```

The rest is re-applied on every boot by a tiny init script placed on `/vendor` (mounted
read-write; `/system` is read-only under dm-verity):

```bash
adb root && adb remount
adb push scripts/zz-pbtune.rc /data/local/tmp/
adb shell "cp /data/local/tmp/zz-pbtune.rc /vendor/etc/init/zz-pbtune.rc"
adb shell "chmod 0644 /vendor/etc/init/zz-pbtune.rc && chown root:root /vendor/etc/init/zz-pbtune.rc"
adb reboot
```

Verify after the reboot:

```bash
adb shell "cat /sys/block/mmcblk0/queue/scheduler"                       # [noop] deadline cfq
adb shell "cat /sys/block/mmcblk0/queue/read_ahead_kb"                   # 1024
adb shell "cat /sys/devices/system/cpu/cpufreq/policy0/scaling_governor" # interactive
```

**About the CPU minimum frequency:** raising `scaling_min_freq` (299 → 624 MHz) only sticks for a
few seconds; MediaTek's PPM power manager re-asserts the minimum. It is not needed — the scheduler,
read-ahead and governor are what remove the stutter.

### Revert

```bat
adb root && adb remount
adb shell rm /vendor/etc/init/zz-pbtune.rc
adb shell setprop persist.sys.io.scheduler ""
adb reboot
```

---

## TWRP recovery (community port)

There is **no official TWRP** for this tablet. A working 32-bit **TWRP 3.7.0** port is published
in the
[**twrp-3.7.0-pbtab100-2g4 release**](https://github.com/Tronshark/pbtab100-2g4-lineageos/releases/tag/twrp-3.7.0-pbtab100-2g4)
and committed at [`twrp/twrp-3.7.0-pbtab100-2g4.img`](twrp/twrp-3.7.0-pbtab100-2g4.img).

| Item | Value |
|---|---|
| Supported device | **PBTAB100-2G4 only** |
| Architecture | `armeabi-v7a` (32-bit) — the stock kernel is 32-bit |
| Kernel | this tablet's own stock recovery kernel (Linux 4.4.146) |
| Target | `recovery` partition, 24 MiB, AOSP header v1 / page 2048 |
| Display | 600x1024 portrait (`persist.twrp.rotation=270`) |

**How it was built:** the stock kernel + a 32-bit ARM TWRP 3.7 ramdisk from the Samsung Galaxy A02
(MT6739, `armeabi-v7a`), the real PBTAB100 partition map, repacked in this tablet's exact
boot-image format. A 64-bit donor (such as the Lenovo TB-7305X TWRP) will **not** boot.

Two fixes were required:

* the panel is natively **landscape** with `ro.sf.hwrotation=270`; the image sets
  **`persist.twrp.rotation=270`**, which rotates the UI *and* the touch mapping to portrait;
* TWRP's ADB needed **`sys.usb.ffs.aio_compat=1`** (the donor used `0`) to enumerate.

Flash with **BROM**, because `fastboot flash` is broken on this LK (it tries to fetch a
nonexistent `super` partition):

```bat
python mtk.py w recovery twrp-3.7.0-pbtab100-2g4.img
```

Then hold **Volume Up + Power** to open the boot-mode menu, choose **Recovery** with Volume Up and
confirm with Volume Down. Rollback with the included stock recovery image.
**Only the `recovery` partition changes** — Android, boot and userdata are untouched. Full
instructions, keys and checksums: [`docs/TWRP.md`](docs/TWRP.md).

---

## LineageOS Recovery 18.1 (community port)

**There is no official Lineage Recovery** for this tablet. A working 32-bit **LineageOS Recovery
18.1 (Android 11)** port is published in the
[**lineage-recovery-18.1-pbtab100-2g4 release**](https://github.com/Tronshark/pbtab100-2g4-lineageos/releases/tag/lineage-recovery-18.1-pbtab100-2g4)
and committed at
[`lineage_recovery/lineage-recovery-18.1-pbtab100-2g4.img`](lineage_recovery/lineage-recovery-18.1-pbtab100-2g4.img).

| Item | Value |
|---|---|
| Supported device | **PBTAB100-2G4 only** |
| Recovery | LineageOS Recovery 18.1 (Android 11) |
| Architecture | `armeabi-v7a` (32-bit) — the stock kernel is 32-bit |
| Kernel | this tablet's own stock recovery kernel (Linux 4.4.146) |
| Donor ramdisk | LineageOS-for-microG `klte` (Galaxy S5, MSM8974) recovery, `20260930` |
| Display | 600x1024 portrait (`ro.minui.default_rotation=ROTATION_LEFT`) |
| Target | `recovery` partition, 24 MiB, AOSP header v1 / page 2048 |

**How it was built:** the stock kernel + a genuine 32-bit `armeabi-v7a` Lineage Recovery ramdisk
from the Galaxy S5 (`klte`), the real PBTAB100 partition map, and the stock MTK `init.recovery.*.rc`
(MTK configfs USB, `sys.usb.ffs.aio_compat=1`, UDC `musb-hdrc`), repacked in this tablet's exact
boot-image format. A 64-bit donor will **not** boot.

Device-specific work:

* **Rotation**: `ro.minui.default_rotation=ROTATION_LEFT` (same direction as TWRP's working 270°).
* **ADB**: root shell works (`ro.adb.secure=0`), USB `18d1:d001`.
* **Back arrow**: the donor's 512x320 logo is sized for a 1080-wide phone; on this 600-wide panel
  it pushed the touch back arrow off the left edge (x = −18). The port ships **384x240** logos so
  the chevron sits at x = 14, y = 80 — visible and tappable.

Flash with **BROM** (same reason as TWRP — `fastboot flash` is broken on this LK):

```bat
python mtk.py w recovery lineage-recovery-18.1-pbtab100-2g4.img
```

Then hold **Volume Up + Power**, choose **Recovery** with Volume Up, confirm with Volume Down.
**Only the `recovery` partition changes.** Rollback to TWRP or stock with the included scripts.
Full instructions, keys and checksums: [`docs/LINEAGE_RECOVERY.md`](docs/LINEAGE_RECOVERY.md).

---

## Custom boot splash + no-warning LK (optional)

Two independent boot-visual mods are included with reproducible builders. Both were flashed over
BROM and verified on the reference unit.

**Custom splash** — replaces the four boot frames inside the stock `logo` container and keeps
every charging-animation slot:

```bat
logo\flash-logo-brom.bat
```

See [`logo/README.md`](logo/README.md) for the container layout and the pixel format (600x1024
portrait, **BGRA**, 6 bits per channel — an 8-bit build does not fit). Stock rollback:
`python mtk.py w logo stock\logo.img`.

**No-warning LK** — removes the orange "Your device has loaded a different operating system"
screen from the bootloader:

```bat
lk\flash-lk-nowarn-brom.bat
```

This writes **only** `lk` (`mmcblk0p22`). It is the riskiest optional mod here — read
[`lk/README.md`](lk/README.md) first. Stock rollback: `python mtk.py w lk stock\lk.img`.

---

## Off-mode charging screen (Samsung One UI 6 style)

The stock charger draws a **sideways** battery and then blanks the panel while
leaving the backlight on — on this tablet that shows a **white/grey lit screen**
instead of black. [`charger/`](charger/) replaces it with a self-contained,
portrait charging screen that needs no compiler or NDK:

* a large green **ring** filled to the exact live battery percentage (read from
  `/sys/class/power_supply/battery/capacity` every second);
* the **percentage** in the centre and an estimated **"X h YY min to full"**
  line below, recalculated for each charge level from the pack capacity;
* short **Power** = wake for 15 s (tap again to turn off), hold ~3 s = boot
  Android, **Volume Up/Down** = flip rotation (saved to `/vendor/pbtab/config`);
* unplug = screen off, then power off after 15 s;
* the screen goes **fully black** (backlight off) after the timeout, not white.

Frames are pre-rotated into the 1024x600 framebuffer layout and written to all
three virtual buffers, so portrait is correct regardless of which buffer the
controller scans. Only colours with `R == B` are used, so a possible red/blue
channel swap cannot change the look.

```bat
charger\install-charger.bat     :: writes only to /vendor
charger\uninstall-charger.bat   :: restores the stock charger
```

Full details, the frame format, regeneration and debug logs:
[`charger/README.md`](charger/README.md).

---

## Flip Clock screen saver

The built-in screen saver list on this GSI only offers **Clock** (a fixed AOSP
analog face), **Colours**, **Photo Frame** and **Photo Table**. [`flipclock/`](flipclock/)
adds a custom **split-flap flip clock** as a proper Android `DreamService`, so it
shows up in **Settings → Display → Screen saver** like any built-in face:

* four flipping cards for **HH:MM** (follows the 12/24-hour setting);
* the **day and date** underneath;
* a **battery icon with the live percentage** and `Charging` in green while
  plugged in;
* pure black background, tap to dismiss.

It is a tiny signed APK built with the SDK toolchain directly — no Gradle,
no root, nothing written outside the app:

```bat
flipclock\build.ps1                 :: builds flipclock.apk
flipclock\install-screensaver.bat   :: installs + selects it as the screen saver
```

Preview it from **Settings → Display → Screen saver → Flip Clock → Start now**,
or just let it start while charging / docked. Build details and removal steps:
[`flipclock/README.md`](flipclock/README.md).

---

## Restoring stock

Small stock partitions are in [`stock/`](stock/) with checksums in
[`stock/SHA256SUMS.txt`](stock/SHA256SUMS.txt). The **complete restorable firmware subset**
(stock `system` and `vendor` included) is published as GitHub **Release assets** — see
[`docs/FULL_DUMP.md`](docs/FULL_DUMP.md) for the file list, hashes, split/join instructions and
restore commands. Device-unique partitions (`nvram`, `nvdata`, `persist`, `protect*`, `tee*`,
`metadata`, …) are intentionally not published.

Minimal restore of a broken boot (e.g. after a bad Magisk patch):

```bat
python mtk.py w boot stock\boot.img
python mtk.py reset
```

Full restore to the original Android 9 firmware:

```bat
python mtk.py w boot      stock\boot.img
python mtk.py w recovery  stock\recovery.img
python mtk.py w dtbo      stock\dtbo.img
python mtk.py w logo      stock\logo.img
python mtk.py w lk        stock\lk.img
python mtk.py e metadata,userdata,cache,frp
python mtk.py reset
```

(Plus `vendor` and `system` from your own dump.)

---

## Known quirks

* **SELinux is permissive** in this GSI build, and LineageOS shows a *Trust → System security*
  alert ("SELinux is not enforcing"). It is only a warning. You can silence just that channel:
  Settings → Notifications → Android System → **Trust alerts** → off.
  Do **not** switch to enforcing blindly — the stock vendor HALs are not fully labelled for it.
* **Shared storage on first boot.** If `/storage/emulated/0` is missing (camera app crashes with
  a `getExternalFilesDir()` null pointer), do a clean reboot once. Never "restart" `installd` or
  `vold` by hand with `setprop ctl.restart` — on this GSI it leaves them stuck in `stopping` and
  breaks storage until the next reboot.
* **Android 12L taskbar.** Fix with the density override above.
* **No Google Play.** The `bvN` image is vanilla. Use Aurora Store, or flash the `bgN` GApps
  variant if you really need Play Services (at the cost of RAM).
* **2 GB RAM.** Android 12 is usable; Android 11 (18.1) is lighter, and the
  [performance tuning](#performance-tuning-2-gb-ram) above is the single biggest speed-up. Keep
  animations short and avoid resident heavy apps.

---

## Repo contents

```
stock/                  small stock partitions (boot, recovery, dtbo, logo, lk, preloaders)
scripts/                flashing, dumping, unpacking and performance-tuning helpers
twrp/                   TWRP 3.7 port: image, fallback, flash/rollback scripts, checksums
lineage_recovery/       LineageOS Recovery 18.1 port: image, fallback, flash/rollback scripts
lk/                     unlock-warning-free lk image, builder, BROM flash/rollback script
logo/                   custom boot splash, source art, preview, builder, BROM flash script
charger/                Samsung-style off-mode charging screen (frames + script)
flipclock/              custom split-flap clock screen saver (Android Daydream APK)
docs/ARTICLE.md         the long write-up (publishable)
docs/TWRP.md            TWRP port: how it was built, flashing, keys, limitations
docs/LINEAGE_RECOVERY.md Lineage Recovery port: how it was built, flashing, keys, limitations
docs/FULL_DUMP.md       full stock firmware release: files, hashes, join + restore guide
docs/PARTITIONS.md      full partition map
SHA256SUMS-stock.txt    checksums for every published release asset
```

Stock `system` + `vendor` + modem firmware are attached to the **Releases** page, not committed
here (GitHub caps a release file at 2 GiB; `system.img` is split into two parts).

## Credits

* [Andy Yan](https://github.com/AndyCGYan) — LineageOS GSI builds
* [Phh-Treble](https://github.com/phhusson) — the GSI base
* [mtkclient](https://github.com/bkerler/mtkclient) — MediaTek BROM flashing
* LineageOS team

## Disclaimer

Flashing firmware can brick your device. `preloader`/`lk` images are especially dangerous — a bad
write there can require a test-point recovery. Everything here was validated on one
PBTAB100-2G4 unit; your hardware revision may differ. Use at your own risk.
