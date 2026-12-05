# Flip Clock screen saver

A small, self-contained **Daydream** (Android screen saver) with a custom
split-flap clock face for the **PBTAB100-2G4**. It replaces the fixed AOSP
analog clock face with a real flip clock, and shows the date plus live battery
/ charging state.

![preview](preview.png)

The screenshot above is the app running as the actual system screen saver on
the tablet (600x1024 portrait).

## What it shows

* **HH:MM** as four flipped cards (`1 2 : 3 4`), following the system
  12/24-hour setting (AM/PM shown above the colon in 12-hour mode).
* The cards **flip** with a split-flap animation when a digit changes.
* The **day and date** (`Saturday, December 6, 2026`), localised.
* A **battery icon + percentage**, and `Charging` with a green fill while
  plugged in. It updates live from `ACTION_BATTERY_CHANGED`.
* Pure black background; a tap dismisses the dream and returns to the lock
  screen.

There is also a normal launcher icon that opens the same clock full-screen
(`PreviewActivity`) so the face can be checked without waiting for the screen
saver. Tap anywhere in the preview to close it.

## Install

Build the APK (needs the Android SDK + JDK; no Gradle), then install and select
it as the screen saver:

```bat
cd flipclock
build.ps1                 :: produces flipclock.apk
install-screensaver.bat   :: installs and selects it
```

`install-screensaver.bat` will run `build.ps1` automatically if
`flipclock.apk` is missing.

It only installs an ordinary app (`com.tronshark.flipclock`) and writes the
three `secure` settings that select the screen saver:

| Setting | Value |
|---|---|
| `screensaver_components` | `com.tronshark.flipclock/.FlipClockDream` |
| `screensaver_default_component` | `com.tronshark.flipclock/.FlipClockDream` |
| `screensaver_enabled` | `1` |
| `screensaver_activate_on_sleep` | `1` |
| `screensaver_activate_on_dock` | `1` |

Nothing on `/system`, `/vendor` or the bootloader is touched.

To check it: **Settings → Display → Screen saver → Flip Clock → Start now**, or
let it start while charging / docked after the screen times out.

## Remove

```bat
adb uninstall com.tronshark.flipclock
adb shell settings delete secure screensaver_components
adb shell settings delete secure screensaver_default_component
```

After removing the app the system falls back to the built-in Colors / Photo
Table dreams.

## Build details

No Gradle project is required. [`build.ps1`](build.ps1) runs the standard SDK
toolchain directly:

1. `aapt package` → `R.java` and packaged resources;
2. `javac` (source/target 1.8, boot class path = `android.jar`) → classes;
3. `d8` → `classes.dex`;
4. `aapt add` the dex, `zipalign`, then `apksigner` with a local debug key.

Target SDK 30 (Android 11), min SDK 21. The clock is drawn entirely on a
`Canvas` in [`FlipClockView.java`](app/src/com/tronshark/flipclock/FlipClockView.java),
so there are no image or font assets to ship.

## Files

| Path | Purpose |
|---|---|
| `app/AndroidManifest.xml` | launcher activity + `DreamService` declaration |
| `app/src/.../FlipClockView.java` | the clock face and flip animation |
| `app/src/.../FlipClockDream.java` | the `DreamService` host |
| `app/src/.../PreviewActivity.java` | launcher preview |
| `build.ps1` | build + sign |
| `install-screensaver.bat` | install + select as screen saver |
| `make_icon.py` | generates the launcher icon |
