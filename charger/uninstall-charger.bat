@echo off
setlocal
title Uninstall pocket charger - PBTAB100-2G4
echo ============================================================
echo   Remove the custom off-mode charging UI
echo   Device: PBTAB100-2G4 (MT6739 / MT8765WB)
echo ------------------------------------------------------------
echo   Restores the stock AOSP charger: removes only the files the
echo   installer wrote to /vendor. Nothing on /system, /boot, /data
echo   or the bootloader is touched.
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

echo Removing custom charger files...
adb shell "rm -f /vendor/etc/init/pocketcharger.rc; rm -rf /vendor/pbtab; sync"
if errorlevel 1 goto :fail

echo.
echo Removed. The stock AOSP charger will handle off-mode charging again
echo (on this tablet it shows the old sideways battery / lit blank screen).
echo Reboot into charger mode to confirm, or reinstall with install-charger.bat.
echo.
pause
exit /b 0

:fail
echo.
echo ERROR: uninstall failed.
echo Make sure the tablet is booted, USB debugging is enabled and `adb root` works.
pause
exit /b 1
