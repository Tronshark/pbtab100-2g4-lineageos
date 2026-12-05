@echo off
setlocal
title Restore stock boot - PBTAB100-2G4
echo ============================================================
echo   Restores the STOCK boot image (kernel + ramdisk).
echo   Use this to unbrick a device that boot-loops after a bad
echo   boot patch (e.g. Magisk) while still on stock firmware.
echo ============================================================
echo.
echo   Tablet must be OFF, then plug USB in with no buttons held.
echo.
pause

if not defined MTKCLIENT set "MTKCLIENT=%USERPROFILE%\Downloads\mtkclient-main\mtkclient-main"
if not defined PYTHON set "PYTHON=python"

if not exist "%MTKCLIENT%\mtk.py" (
  echo ERROR: mtk.py not found in "%MTKCLIENT%"
  pause
  exit /b 1
)

pushd "%MTKCLIENT%"
"%PYTHON%" mtk.py w boot "%~dp0..\stock\boot.img"
if errorlevel 1 goto fail
"%PYTHON%" mtk.py reset
popd
echo.
echo Stock boot restored.
pause
exit /b 0

:fail
popd
echo.
echo *** FAILED ***
pause
exit /b 1
