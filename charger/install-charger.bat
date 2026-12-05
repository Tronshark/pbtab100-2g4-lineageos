@echo off
setlocal
title Install pocket charger - PBTAB100-2G4
echo ============================================================
echo   Install the Samsung One UI 6 style off-mode charging UI
echo   Device: PBTAB100-2G4 (MT6739 / MT8765WB)
echo ------------------------------------------------------------
echo   Writes only to the writable /vendor partition:
echo     /vendor/pbtab/                       script + frames
echo     /vendor/etc/init/pocketcharger.rc    init hook
echo   Nothing on /system, /boot, /data or the bootloader
echo   is touched.
echo.
echo   Revert with:  charger\uninstall-charger.bat
echo ============================================================
echo.

where adb >nul 2>&1
if errorlevel 1 (
  echo ERROR: adb was not found in PATH.
  pause
  exit /b 1
)

echo Waiting for the tablet...
adb wait-for-device
echo Requesting root...
adb root
timeout /t 2 /nobreak >nul
adb wait-for-device

echo Remounting /vendor read-write...
adb shell "mount -o rw,remount /vendor"
if errorlevel 1 goto :fail

if not exist "%~dp0build\frames\cw\000_0.raw.gz" (
  echo Generating frames...
  where python >nul 2>&1
  if errorlevel 1 (
    echo ERROR: python was not found and the frames are not built yet.
    pause
    exit /b 1
  )
  pushd "%~dp0"
  python build_frames.py --out build\frames --step 2 --pulses 2 --rotations cw,ccw --charge-ma 1500 --preview preview.png
  if errorlevel 1 (
    popd
    goto :fail
  )
  popd
)

echo Creating /vendor/pbtab...
adb shell "mkdir -p /vendor/pbtab/frames"
if errorlevel 1 goto :fail

echo Pushing frames (204 files, about 12 MiB)...
adb push "%~dp0build\frames" /vendor/pbtab/
if errorlevel 1 goto :fail

echo Pushing script and init hook...
adb push "%~dp0pocketcharger.sh" /vendor/pbtab/pocketcharger.sh
if errorlevel 1 goto :fail
adb push "%~dp0pocketcharger.rc" /vendor/etc/init/pocketcharger.rc
if errorlevel 1 goto :fail

echo Setting permissions...
adb shell "chmod 755 /vendor/pbtab/pocketcharger.sh; chmod 644 /vendor/etc/init/pocketcharger.rc; chmod 644 /vendor/pbtab/frames/*/*.raw.gz; [ -f /vendor/pbtab/config ] || echo ccw > /vendor/pbtab/config; chmod 644 /vendor/pbtab/config; sync"
if errorlevel 1 goto :fail

echo.
echo Installed. Frame count on device:
adb shell "find /vendor/pbtab/frames -type f | wc -l"
echo.
echo TEST IT:
echo   1. Power the tablet fully off.
echo   2. Plug in USB (PC or charger) while it is off.
echo   3. A charging ring with the live percentage and time-to-full appears,
echo      then goes dark after ~15 s.
echo   4. Short Power press  = wake the screen for ~15 s.
echo   5. Hold Power ~3 s    = boot Android.
echo   6. If the screen is sideways, press Volume Up/Down to rotate.
echo      The choice is saved to /vendor/pbtab/config.
echo.
echo Logs after booting Android:  adb shell "dmesg ^| grep pocketcharger"
echo.
echo If the screen ever stays black: hold Power ~10 s to force a reset,
echo then boot normally and run  charger\uninstall-charger.bat
echo.
pause
exit /b 0

:fail
echo.
echo ERROR: install failed.
echo Make sure the tablet is booted, USB debugging is enabled and `adb root` works.
pause
exit /b 1
