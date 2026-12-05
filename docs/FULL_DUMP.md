# Full stock firmware dump — PBTAB100-2G4

Unmodified partition dumps from a **Precision Biometric PBTAB100-2G4** running the stock
Android 9 firmware (`PPR1.180610.011`, build 2022-10-22, security patch 2022-10-05).

They are published as **GitHub Release assets** on the
[`stock-20261204` release](https://github.com/Tronshark/pbtab100-2g4-lineageos/releases/tag/stock-20261204),
not as repo files, because they are large.

To keep the download practical the two big ext4 images are **gzip-compressed**, and `system.img`
is additionally **split into 200 MiB parts** (GitHub times out on very large single uploads).
Everything else is a plain image.

> ⚠️ **Read the warnings below before flashing anything.** Some partitions are device-unique and
> are deliberately **not** published (see [What is not here](#what-is-not-here)).

---

## Assets

All hashes are SHA-256. The canonical list is also in
[`SHA256SUMS-stock.txt`](../SHA256SUMS-stock.txt).

### Ready-to-flash partitions

| File | Size (bytes) | SHA-256 |
|---|---:|---|
| `boot.img` | 25,165,824 | `8b53c95cf370198a27a8ca37286bf89237dc7a8d7425f2848089b12440dfc1bc` |
| `boot_para.img` | 1,048,576 | `30e14955ebf1352266dc2ff8067e68104607e750abb9d3b36582b8af909fcb58` |
| `para.img` | 524,288 | `68e71eb3b793b7617ed8e575e5a2d35152b090c86ea109bbc04b93ed481a4196` |
| `recovery.img` | 25,165,824 | `6d6cfcd88a7a110b4cf29e0e3c286b8adfbceb751f3dd28ff5d6239ad217526c` |
| `dtbo.img` | 8,388,608 | `0a6e7b0dbc194601a25594619a6d8c480acceecfc3337264215c5bea674599ee` |
| `logo.img` | 8,388,608 | `ad9d015165abd72b2851f5454604d07003ece26885a91bf30b4292498fea2634` |
| `lk.img` | 1,048,576 | `080f2744a14eee21933603acff625dc034ea6b73b66a0088c54ba766e33ef34d` |
| `lk2.img` | 1,048,576 | `080f2744a14eee21933603acff625dc034ea6b73b66a0088c54ba766e33ef34d` |
| `loader_ext1.img` | 65,536 | `eb654fd8caaf2df15909a84bbec75de626b85d6a3d9ec60b5d81f15a0e9bd705` |
| `loader_ext2.img` | 65,536 | `eb654fd8caaf2df15909a84bbec75de626b85d6a3d9ec60b5d81f15a0e9bd705` |
| `preloader_a.img` | 4,194,304 | `4820726f1450b9b60c4f2d919db225755c0e5b0048b975cd70aad2ab5730c103` |
| `preloader_b.img` | 4,194,304 | `4820726f1450b9b60c4f2d919db225755c0e5b0048b975cd70aad2ab5730c103` |
| `md1img.img` | 67,108,864 | `84b8bf26e02536ab7e923b50f5e25ea93ea92da3b4bb7f011124f6532b69b71c` |
| `md1dsp.img` | 16,777,216 | `c94926a481cd2207b4ecc7d08a0279fed561ad9c3e08af46ac855fcf9d49cbfa` |
| `mcupmfw.img` | 1,048,576 | `50b5cd3a299622858d921701955f8f7117abf473b6c090b8f4eefe21f5388f9e` |
| `spmfw.img` | 1,048,576 | `9d5a216009070aecf6e8fbd4a2443fb386a87ec7780b7792ba0a94705b16ae55` |
| `gz1.img` | 16,777,216 | `080acf35a507ac9849cfcba47dc2ad83e01b75663a516279c8b9d243b719643e` |
| `gz2.img` | 16,777,216 | `080acf35a507ac9849cfcba47dc2ad83e01b75663a516279c8b9d243b719643e` |

### Compressed big images

| File | Size (bytes) | SHA-256 | Extracts to |
|---|---:|---|---|
| `vendor.img.gz` | 86,213,091 | `16edf277715f729e61ff79fbc0fba45e21707b8a76c064e51ebee22a9f105dec` | `vendor.img` |
| `system.img.gz.001` | 209,715,200 | `b0ed3d64070cb2e04b00b00673486b9f5b5a5926dbea3448897eb8c0f11e267a` | part 1/5 |
| `system.img.gz.002` | 209,715,200 | `ce446da0afb0609c874f2bf7174cc30eead1b68891d2089e92efb451dcef5d58` | part 2/5 |
| `system.img.gz.003` | 209,715,200 | `bc65748028b194d3cd73a4abf2ef81f0743be049ca48345020301986f82f3826` | part 3/5 |
| `system.img.gz.004` | 209,715,200 | `251b3a4bcb06fe074d6bf55b54e113505a836f877cf66570b52256c2f209acd3` | part 4/5 |
| `system.img.gz.005` | 91,684,944 | `e7b14566be33f6805c8963d21e6830e9abf10df1847972caac625315ffc2cad6` | part 5/5 |

After joining all five parts and gunzipping, `system.img` must be:

```
size   2684354560
sha256 42277bd3e9a5a6334b63fddd2eb15f12a8b752ff659e2cabd1ede7589a474114
```

After gunzipping `vendor.img.gz`, `vendor.img` must be:

```
size   578813952
sha256 c0da8eb8f90dc2be6361d51548f9914794d8062e920ab1bc5b692cb576278df7
```

---

## Rebuilding `system.img`

**Windows (CMD)**

```bat
copy /b system.img.gz.001 + system.img.gz.002 + system.img.gz.003 + system.img.gz.004 + system.img.gz.005 system.img.gz
gzip -d system.img.gz
certutil -hashfile system.img SHA256
```

**Linux / macOS**

```bash
cat system.img.gz.00* > system.img.gz
gzip -d system.img.gz
sha256sum system.img
```

**7-Zip (any OS)**

1. Join the parts first with `copy /b` (Windows) or `cat` (Unix).
2. Right-click `system.img.gz` → **7-Zip → Extract** → `system.img`.

**With the included script** (verifies each part's hash):

```bash
python scripts/split_release.py join system.img.gz
gzip -d system.img.gz
```

> `split_release.py join` reads `system.img.gz.001…005` from the current folder and checks them
> against a `parts.sha256` file if present.

---

## Restoring stock with mtkclient

Put the tablet in BROM/preloader mode: power it off, plug the USB cable into the PC, then hold
**Power + Vol+ + Vol− together** (all three) until Windows shows `MediaTek USB Port`. Then
from the mtkclient folder (after rebuilding `system.img` and `vendor.img`):

```bat
python mtk.py w boot       boot.img
python mtk.py w recovery   recovery.img
python mtk.py w dtbo       dtbo.img
python mtk.py w logo       logo.img
python mtk.py w lk         lk.img
python mtk.py w lk2        lk2.img
python mtk.py w md1img     md1img.img
python mtk.py w md1dsp     md1dsp.img
python mtk.py w vendor     vendor.img
python mtk.py w system     system.img
python mtk.py e metadata,userdata,cache,frp
python mtk.py reset
```

First boot of the stock ROM takes 5–10 minutes.

> Leave `preloader` and `tee` alone unless you are recovering a device that will not enter BROM
> at all. A bad write to `preloader` can require opening the tablet and shorting test points.

### Minimal “unbrick the boot” restore

If the device only fails to boot because of a bad boot image (e.g. a Magisk patch):

```bat
python mtk.py w boot boot.img
python mtk.py reset
```

---

## What is *not* here, and why

The original dump also contained these partitions. They are **intentionally excluded** from the
public release because they carry device-unique data (IMEI, Wi-Fi/Bluetooth MAC addresses,
calibration, DRM or encryption keys). Flashing another unit's copies can break radios, break DRM,
or be illegal:

| Partition | Why it is excluded |
|---|---|
| `nvram.img` | Wi-Fi/BT MAC, radio calibration, IMEI-related data |
| `nvdata.img` | IMEI / radio calibration |
| `nvcfg.img` | device configuration |
| `persist.img` | sensor calibration, Wi-Fi MAC |
| `protect1.img`, `protect2.img` | DRM/Widevine keys |
| `sec1.img` | device security data |
| `seccfg.img` | bootloader lock state |
| `proinfo.img` | product/serial info |
| `tee1.img`, `tee2.img` | TrustZone / device keys |
| `metadata.img` | **FDE key material** (would allow decrypting the owner's data) |
| `frp.img` | factory-reset-protection state |
| `expdb.img` | bootloader logs, may contain identifiers |
| `flashinfo.img` | secure-boot / device info |
| `cache.img` | disposable cache, empty on a clean device |

You do **not** need these to restore a working stock system. Keep your own dump of them if you
modify your device — they are unique to your unit.

---

## Notes

* The dump was taken with `dd` from a rooted Android 9 system and verified by SHA-256.
* `preloader_a.img` / `preloader_b.img` are dumps of `mmcblk0boot0` / `mmcblk0boot1`.
* `lk.img` and `lk2.img` are identical on this unit, as are `gz1`/`gz2` and both preloaders.
* The stock `system` is Android 9 with full-disk encryption; the `vendor` fstab is what limits
  Android 13+ from booting (see the main README).
