@echo off
setlocal
title Install Flip Clock screen saver - PBTAB100-2G4
echo ============================================================
echo   Install the Flip Clock screen saver (Daydream)
echo   Device: PBTAB100-2G4 (MT6739 / MT8765WB)
echo ------------------------------------------------------------
echo   Installs a small APK and selects it as the system
echo   screen saver. Nothing on /system or the bootloader is
echo   touched; uninstall with: adb uninstall com.tronshark.flipclock
echo ============================================================
echo.

where adb >nul 2>&1
if errorlevel 1 (
  echo ERROR: adb was not found in PATH.
  pause
  exit /b 1
)

if not exist "%~dp0flipclock.apk" (
  echo APK not found, building it first...
  powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0build.ps1"
  if errorlevel 1 goto :fail
)

echo Waiting for the tablet...
adb wait-for-device

echo Installing APK...
adb install -r "%~dp0flipclock.apk"
if errorlevel 1 goto :fail

echo Selecting Flip Clock as the screen saver...
adb shell settings put secure screensaver_components com.tronshark.flipclock/com.tronshark.flipclock.FlipClockDream
adb shell settings put secure screensaver_default_component com.tronshark.flipclock/com.tronshark.flipclock.FlipClockDream
adb shell settings put secure screensaver_enabled 1
adb shell settings put secure screensaver_activate_on_sleep 1
adb shell settings put secure screensaver_activate_on_dock 1

echo Opening the preview...
adb shell am start -n com.tronshark.flipclock/.PreviewActivity

echo.
echo Done. The screen saver is now "Flip Clock".
echo   - Tap anywhere to close the preview.
echo   - Settings - Display - Screen saver shows "Flip Clock" and "Start now".
echo   - It also appears while charging / docked after the screen times out.
echo.
pause
exit /b 0

:fail
echo.
echo ERROR: install failed.
echo Make sure the tablet is booted and USB debugging is enabled.
pause
exit /b 1
