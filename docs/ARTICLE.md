# This obscure 2 GB tablet runs Android 12 — here's how (PBTAB100-2G4 / MT8765WB)

*How I took a 2019-era, Android 9, 2 GB "Precision Biometric" tablet with almost zero online
documentation and got LineageOS 19.1 (Android 12) booting on it — and why Android 13 is a
dead end without a custom vendor image.*

If you own a **Precision Biometric PBTAB100-2G4**, you probably know the feeling: the model
number returns almost nothing on Google, XDA has no thread, and the manufacturer's update policy
is "no". Mine shipped with Android 9 Pie, a security patch from October 2022, and a MediaTek
MT8765WB (MT6739 family) SoC. Two gigabytes of RAM. Sixteen gigabytes of storage. The kind of
device that ends up in a drawer the moment a web page gets heavy.

The good news: this tablet is **Project Treble compliant**, and that changes everything.

---

## The short version

| Item | Value |
|---|---|
| Device | Precision Biometric PBTAB100-2G4 (vendor-internal: Lenovo Tab M7 class, board `tb8765ap1_bsp`) |
| SoC | MediaTek MT8765WB / MT6739, quad-core Cortex-A53, 32-bit Android userspace |
| RAM / storage | 2 GB / 16 GB eMMC |
| Display | 600 × 1024, 160 dpi |
| Stock | Android 9 (PPR1.180610.011), kernel 4.4.146, VNDK 28, A-only, system-as-root |
| **Working upgrade** | **LineageOS 19.1 (Android 12) `a64_bvN` or LineageOS 18.1 (Android 11) `a64_bvS` GSI by Andy Yan** |
| Smoother daily driver | **LineageOS 18.1 (Android 11)** on 2 GB, after the tuning described below |
| Android 13+ | Does **not** boot (FDE removed — details below) |

---

## Why a GSI, and which one

There is no official LineageOS build for this tablet, and nobody is going to maintain one for a
2 GB device from 2019. What it does have is **Treble**: a stable vendor interface (VNDK 28) that
lets a generic system image from another device boot on top of the stock vendor partition.

Three details decide which GSI you need, and getting any of them wrong means a boot loop:

### 1. `a64`, not `arm64`

The SoC is 64-bit, but the shipped Android is **32-bit only** (`armeabi-v7a`), and the stock
kernel exposes a 64-bit binder with a 32-bit userspace. That is exactly what the **`a64`** GSI
family is for: 32-bit userspace, 64-bit binder. The `arm64`/`64` family will not boot here, and
plain `arm` (32-bit binder) is a worse fit.

### 2. Standard VNDK, not `vndklite`

This vendor ships a **full VNDK 28**, so you use the standard image, not the `vndklite` variant.
`vndklite` is for devices with a cut-down vendor — using it here would be the wrong ABI surface.

### 3. `bvN` vanilla

For 2 GB of RAM, skip GApps. `bvN` = vanilla, no Google services, no baked-in root. `bvS` adds an
optional superuser toggle; `bgN` bundles GApps and is noticeably heavier. The Android 12 image I
run is `lineage-19.1-20250606-UNOFFICIAL-a64_bvN` from
[Andy Yan's GSI builds](https://sourceforge.net/projects/andyyan-gsi/files/lineage-19.x/).

---

## The failed attempt: Android 13

Naturally, I tried the newest thing first: LineageOS 20 (Android 13), `a64_bvN`. It flashed
cleanly, the boot logo appeared, and then it looped forever.

The log told the story: `/data` never mounted. This tablet's stock `vendor` fstab mounts userdata
with **`forcefdeorfbe`** and stores the key material on a `metadata` partition — classic
**full-disk encryption**. Android 13 **removed FDE support** from `vold` entirely. The vendor
says "encrypt this with FDE", Android 13 says "I don't know what that is", and the system has no
place to write. Boot loop.

That single fact sets the ceiling: **Android 12 is the last release that still speaks FDE**, so
LineageOS 19.1 is the newest practical GSI for this tablet unless someone builds a vendor image
with file-based encryption. Android 10 and 11 (LineageOS 17.1 / 18.1) sit in the same compatible
family, and I later ran Android 11 as a daily driver: it boots on exactly the same `system`-only
flash and is **noticeably lighter on 2 GB**. See [Speed](#speed-why-did-android-12-feel-slow-and-what-fixed-it)
below.

---

## The working recipe

Prerequisites: a USB data cable, a PC with Python, and
[mtkclient](https://github.com/bkerler/mtkclient). **No Zadig or WinUSB driver replacement was
needed** — the bootloader exposes a MediaTek preloader port (`VID_0E8D&PID_0003`) that Windows
already handles.

> ⚠️ This wipes user data. Back up photos and files first.

1. **Decompress and un-sparse the GSI.** The download is a `.gz` containing an Android *sparse*
   image; that must become a flat ext4 image before flashing. A small script (included in the
   repo) handles `.gz`/`.xz` plus the sparse format.
2. **Power the tablet off** and plug in USB with **no buttons held**. The preloader window is only
   a few seconds wide; mtkclient grabs it. If it misses, hold **Vol+ and Vol−** while plugging in.
3. **Write only the system partition:**

   ```bat
   python mtk.py w system lineage-19.1-...-a64_bvN.raw.img
   python mtk.py e metadata,userdata,cache,frp
   ```

   Erasing `metadata` is essential: that is where the old FDE key lives. Erasing `userdata`
   wipes the device, `cache` avoids stale OTA state, `frp` clears the factory-reset protection.
4. **Reset and boot:**

   ```bat
   python mtk.py reset
   ```

   Unplug, hold **Power** for 10–15 seconds, wait. First boot took 3–6 minutes.

The important part: **`boot` and `vendor` stay stock.** The GSI only replaces `/system`. The stock
kernel and the vendor HALs are what keep the camera, Wi-Fi, Bluetooth, sensors, and the
MediaTek power/thermal stack working. This is also why the flash is easy to reverse.

### What changed after boot

Android 12L decided this 600 × 1024 panel (600 dp wide at 160 dpi) deserved a **taskbar**. One
density override fixes it:

```bash
adb shell wm density 200     # 600dp → 480dp, taskbar disappears
adb shell settings put secure navigation_mode 2   # built-in gestural navigation
```

The override persists across reboots.

---

## What actually works

After a week of daily use:

* **Boots and stays booted.** No random reboots, no watchdog resets.
* **Wi-Fi, Bluetooth, audio, touch, sensors** — all working through the stock vendor HALs.
* **Camera** — works, including third-party camera apps. (One caveat: on the very first boot,
  `/storage/emulated/0` can take a reboot to mount. A camera app then crashes with a null
  `getExternalFilesDir()`. Reboot once and it is fine.)
* **Storage** — FDE `/data` mounts; about 10 GB free for apps and media after formatting.
* **Gesture navigation** — the built-in Android 12 implementation works; no extra app needed.
* **SELinux** — permissive in this GSI build. LineageOS shows a "Trust" warning that security is
  weakened. It is cosmetic; you can silence just that notification channel. Switching to
  enforcing without a properly labelled vendor could break camera/storage, so I left it alone.
* **Performance** — honest answer: Android 12 on 2 GB is *usable*; Android 11 is *smooth*. The
  launcher and settings are quicker than the stock Android 9 build, and vanilla (no GApps) is the
  difference between "fine" and "frustrating". The tuning below is what turned Android 11 from
  "okay" into "this feels like a normal tablet".

### Nice-to-haves that work well on it

* **Aurora Store** for Play Store apps without Google services.
* **ReVanced Manager** for a patched YouTube (needs microG/GmsCore for sign-in).
* **Fossify** apps (Camera, Gallery, Calendar, etc.) — small, no ads, no tracking.

---

## Speed: why did Android 12 feel slow, and what fixed it?

On 2 GB, the ROM was only half the problem. The stock vendor defaults that survive under any GSI
are tuned for battery, and they fight the UI:

* **`cfq` I/O scheduler** on a single slow eMMC — the kernel spends time reordering requests it
  cannot reorder usefully.
* **128 KB read-ahead** — every cold app start turns into many small reads.
* **`schedplus` governor** ramping between **299 MHz and 1.27 GHz** — the core sits at 299 MHz
  when you touch the screen and has to ramp before it can draw.
* **No zRAM at all** — this vendor kernel has no zram module, so there is zero swap and memory
  pressure kills background apps.
* A weak PowerVR GE8100 GPU against Android 12's heavier rendering.

I first tried this on Android 12, but the 19.1 `a64_bvN` build **refuses `adb root`**
(`ADB Root access is disabled by system setting`), so the CPU/I/O knobs stayed locked. On
**Android 11 (`18.1 a64_bvS`) `adb root` works**, and the same tablet became smooth.

| Setting | Stock | Tuned |
|---|---|---|
| I/O scheduler | `cfq` | `noop` |
| Read-ahead (`mmcblk0`, `dm-0`) | 128 KB | 1024 KB |
| CPU governor | `schedplus` | `interactive` |
| Animations | 1.0× | 0.5× |
| Background Wi-Fi/BLE scanning | on | off |

The scheduler has a built-in LineageOS hook, so it persists through a property:

```bash
adb root
adb shell setprop persist.sys.io.scheduler noop
```

The rest is re-applied at every boot by one small init script on `/vendor` (mounted read-write;
`/system` is read-only under dm-verity):

```bash
adb root && adb remount
adb push scripts/zz-pbtune.rc /data/local/tmp/
adb shell "cp /data/local/tmp/zz-pbtune.rc /vendor/etc/init/zz-pbtune.rc"
adb shell "chmod 0644 /vendor/etc/init/zz-pbtune.rc && chown root:root /vendor/etc/init/zz-pbtune.rc"
adb reboot
```

One caveat worth documenting: raising the **CPU minimum frequency** (299 → 624 MHz) looks like it
works, then silently reverts within a minute. MediaTek's **PPM** power manager owns CPU limits and
re-asserts the floor; the write is not durable. It also is not necessary — `noop` + large
read-ahead + `interactive` are what remove the stutter, and they *do* persist.

Everything here is reversible (delete the rc file, clear the property, reboot) and touches
neither `system` nor `boot`, so the stock restore path stays intact.

---

## A TWRP that actually works

For a device with no device tree and no forum thread, there was no TWRP either — so backups meant
raw `dd` dumps over ADB. I ported **TWRP 3.7.0** by pairing the tablet's **own stock recovery
kernel** (Linux 4.4.146, 32-bit ARM) with a 32-bit `armeabi-v7a` TWRP ramdisk and this device's real
partition map. A 64-bit donor (such as the Lenovo TB-7305X TWRP) boots to a black screen — the
kernel itself is 32-bit.

Two details mattered:

* **Rotation.** The panel is natively 1024x600 landscape; stock Android fakes portrait with
  `ro.sf.hwrotation=270`. TWRP ignores that property, so the first build was landscape with dead
  touch. TWRP does read **`persist.twrp.rotation`** at runtime: setting it to `270` rotates the UI
  *and* swaps the input mapping to 600x1024.
* **ADB.** The donor set `sys.usb.ffs.aio_compat 0`; this tablet's stock recovery uses `1`. With
  `0`, TWRP's adbd never enumerated.

The result boots to a **portrait, touch-working TWRP** and only writes the `recovery` partition.
Flashing is done through **BROM (`mtkclient`)**, because `fastboot flash` on this LK trips over a
nonexistent `super` partition and times out.

It is published for other owners of the exact model in the
[TWRP release](https://github.com/Tronshark/pbtab100-2g4-lineageos/releases/tag/twrp-3.7.0-pbtab100-2g4),
with the stock recovery included for rollback. Guide: [`TWRP.md`](TWRP.md).

## …and a Lineage Recovery too

TWRP is powerful but heavy for a 600x1024 panel. I also ported **LineageOS Recovery 18.1 (Android
11)** the same way: the tablet's **own stock recovery kernel**, a genuine 32-bit `armeabi-v7a`
recovery ramdisk from the Galaxy S5 (`klte`, via LineageOS-for-microG — LineageOS does not publish
standalone recoveries for most devices), the real partition map, and the stock MTK USB init
(configfs gadget, `sys.usb.ffs.aio_compat=1`, UDC `musb-hdrc`).

The recovery came up portrait with working touch on the first try. One thing broke, and it is a
nice example of why pixel dimensions matter: the touch **back arrow is missing** on submenus. The
cause was not a missing feature but geometry — the donor logo is **512x320**, sized for a 1080-wide
phone. Recovery derives the back-arrow X from the logo width, so on this **600-wide** screen the
arrow was drawn at **x = −18**: almost entirely clipped off the left edge, and its hit box with it.
Scaling the logo assets to **384x240** moved the chevron to **x = 14, y = 80**, fully visible beside
the logo. Nothing in the code changed — only the image sizes.

It is published in the
[Lineage Recovery release](https://github.com/Tronshark/pbtab100-2g4-lineageos/releases/tag/lineage-recovery-18.1-pbtab100-2g4),
with TWRP and stock recovery included for rollback. Guide: [`LINEAGE_RECOVERY.md`](LINEAGE_RECOVERY.md).

---

## Restoring stock

Because the GSI flash only replaces `system`, going back is a matter of writing the stock
`system` and `vendor` images back (or just `boot` if you only broke boot with a bad Magisk
patch). If you applied the [performance tuning](#speed-why-did-android-12-feel-slow-and-what-fixed-it),
also delete `/vendor/etc/init/zz-pbtune.rc` before or after reflashing. I keep a full 3.85 GB partition dump — 41 partitions including `preloader`, `lk`, `dtbo`,
`logo`, `nvram`, `nvdata`, `persist`, `seccfg`, `metadata`, `system`, `vendor` — with SHA-256
checksums. The small, most useful images (`boot`, `recovery`, `dtbo`, `logo`, `lk`, both
preloaders) are published in the GitHub repo linked below so other owners can unbrick or restore
without hunting for firmware that does not exist online.

**Never flash `preloader` or `lk` unless you have to.** A bad write there can turn a recoverable
tablet into a test-point job.

---

## FAQ

**Is there an official LineageOS build for the PBTAB100-2G4?**
No. There is no device tree and no maintainer. This works because of Treble/GSI, not because the
device is officially supported.

**Will Android 13 or 14 ever work?**
Only with a modified vendor image that switches `/data` to file-based encryption (or removes the
`forcefdeorfbe` flag and uses a compatible fstab). That is real development work, not a setting.

**Why not just use the `arm` GSI?**
It may boot, but `a64` matches the stock configuration (32-bit userspace, 64-bit binder) exactly.

**Does Google Play work?**
Not on the `bvN` image. Use Aurora Store, or flash the `bgN` variant and accept the RAM cost.

**Is it worth it?**
If you want a newer Android and a supported app ecosystem on hardware abandoned at Android 9 —
yes. If speed is the priority on 2 GB, run **LineageOS 18.1 (Android 11)** rather than 12, and apply
the tuning above: that is the configuration that actually feels smooth. For me it turned a drawer
tablet into something I use.

---

## Files, scripts and checksums

Everything is on GitHub:
**https://github.com/Tronshark/pbtab100-2g4-lineageos**

The repo contains:

* `stock/` — stock `boot.img`, `recovery.img`, `dtbo.img`, `logo.img`, `lk.img`, both preloader
  images, with SHA-256 checksums.
* `scripts/` — one-click GSI flasher, stock-boot restore, full partition dumper, the `.gz`/`.xz` +
  sparse-image unpacker, and the performance-tuning rc + batch file.
* `twrp/` — **TWRP 3.7.0 port** for the PBTAB100-2G4 (primary + 90-degree fallback, flash and
  rollback scripts, checksums).
* `lineage_recovery/` — **LineageOS Recovery 18.1 port** for the PBTAB100-2G4 (primary + RIGHT
  fallback, flash and rollback scripts, checksums).
* `docs/PARTITIONS.md` — the complete partition map read from the running device.
* `docs/TWRP.md` — how the TWRP port was built, what was fixed, and its limitations.
* `docs/LINEAGE_RECOVERY.md` — how the Lineage Recovery port was built, what was fixed, and its
  limitations.

Verified GSI checksums:

```
lineage-19.1-20250606-UNOFFICIAL-a64_bvN.img.gz
  sha256 C18973FE81EE93B816C113EAC324B723505ABAD7953FC83B72A9D0D0EA8159C3

lineage-19.1-...-a64_bvN.raw.img (decompressed + unsparsed)
  sha256 DD1E0023D3683CA3EE41FC688D5FFBB6384064833AD9AAEEFCF9975443536A65
```

---

## Credits

Andy Yan for the LineageOS GSI builds, Phhusson for the GSI base, the LineageOS team, and
bkerler for mtkclient. Without those three projects this tablet would still be on Android 9.

*Tested on one PBTAB100-2G4 (2 GB / 16 GB, Android 9 stock). Your hardware revision may differ —
flash at your own risk.*
