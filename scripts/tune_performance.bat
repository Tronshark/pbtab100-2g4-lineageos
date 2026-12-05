@echo off
setlocal
title PBTAB100-2G4 - persistent performance tuning
echo ============================================================
echo   Persistent performance tuning
echo   Precision Biometric PBTAB100-2G4 (MT6739 / MT8765WB)
echo ------------------------------------------------------------
echo   Target: LineageOS 18.1 (Android 11) a64_bvS GSI.
echo   adb root must be available (it is on 18.1; 19.1 refuses it).
echo.
echo   Changes:
echo     - eMMC I/O scheduler : cfq  -^> noop   (persistent)
echo     - read-ahead         : 128  -^> 1024 KB (persistent)
echo     - CPU governor       : schedplus -^> interactive (persistent)
echo     - animations         : 1.0x -^> 0.5x
echo     - background scanning: off
echo ------------------------------------------------------------
echo   Nothing on system or boot is modified. Reversible.
echo ============================================================
echo.

where adb >nul 2>&1
if errorlevel 1 (
    echo ERROR: adb was not found in PATH.
    echo Install platform-tools or add its folder to PATH.
    pause
    exit /b 1
)

set "RC=%~dp0zz-pbtune.rc"
if not exist "%RC%" (
    echo ERROR: zz-pbtune.rc is missing next to this script.
    pause
    exit /b 1
)

echo Waiting for the tablet...
adb wait-for-device

echo.
echo Requesting root...
adb root
timeout /t 3 /nobreak >nul
adb wait-for-device

echo.
echo Remounting /vendor read-write...
adb remount
if errorlevel 1 (
    echo WARNING: adb remount reported an error.
    echo If the install below fails, this image may not allow remounting.
)

echo.
echo Installing boot-time tuning script...
adb push "%RC%" /data/local/tmp/zz-pbtune.rc
adb shell "cp /data/local/tmp/zz-pbtune.rc /vendor/etc/init/zz-pbtune.rc"
adb shell "chown root:root /vendor/etc/init/zz-pbtune.rc"
adb shell "chmod 0644 /vendor/etc/init/zz-pbtune.rc"

if errorlevel 1 (
    echo ERROR: could not install /vendor/etc/init/zz-pbtune.rc
    pause
    exit /b 1
)

echo.
echo Setting persistent I/O scheduler property...
adb shell setprop persist.sys.io.scheduler noop

echo.
echo Applying settings that do not need root...
adb shell settings put global window_animation_scale 0.5
adb shell settings put global transition_animation_scale 0.5
adb shell settings put global animator_duration_scale 0.5
adb shell settings put global ble_scan_always_enabled 0
adb shell settings put global wifi_scan_always_enabled 0

adb shell sync

echo.
echo Installed. Current scheduler / read-ahead:
adb shell "cat /sys/block/mmcblk0/queue/scheduler; cat /sys/block/mmcblk0/queue/read_ahead_kb"

echo.
echo Reboot now so the boot script runs:   adb reboot
echo To revert later:
echo   adb root ^&^& adb remount
echo   adb shell rm /vendor/etc/init/zz-pbtune.rc
echo   adb shell setprop persist.sys.io.scheduler ""
echo   adb reboot
echo.
pause
