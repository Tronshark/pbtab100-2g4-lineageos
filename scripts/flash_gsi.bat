@echo off
setlocal
title Flash LineageOS 19.1 a64 GSI - PBTAB100-2G4
echo ============================================================
echo   LineageOS 19.1 / Android 12  a64_bvN  GSI
echo   Writes ONLY the system partition, then wipes data.
echo   Device: Precision Biometric PBTAB100-2G4
echo ============================================================
echo.
echo   BEFORE CONTINUING:
echo     1. Tablet is POWERED OFF.
echo     2. Plug USB in with NO buttons held.
echo     3. Do NOT install or replace drivers with Zadig.
echo.
echo   Usage: drag the raw .img onto this file, or run:
echo          flash_gsi.bat path\to\system.raw.img
echo.

if "%~1"=="" (
  echo ERROR: no image given.
  pause
  exit /b 1
)
set "IMAGE=%~f1"
if not exist "%IMAGE%" (
  echo ERROR: image not found: %IMAGE%
  pause
  exit /b 1
)

rem --- edit these two lines if your paths differ -----------------
if not defined MTKCLIENT set "MTKCLIENT=%USERPROFILE%\Downloads\mtkclient-main\mtkclient-main"
if not defined PYTHON set "PYTHON=python"
rem ---------------------------------------------------------------

if not exist "%MTKCLIENT%\mtk.py" (
  echo ERROR: mtk.py not found in "%MTKCLIENT%"
  echo Set MTKCLIENT to your mtkclient folder and retry.
  pause
  exit /b 1
)

pushd "%MTKCLIENT%"

echo.
echo [1/3] Writing system ... this takes several minutes.
"%PYTHON%" mtk.py w system "%IMAGE%"
if errorlevel 1 goto fail

echo.
echo [2/3] Erasing metadata, userdata, cache, frp ...
"%PYTHON%" mtk.py e metadata,userdata,cache,frp
if errorlevel 1 goto fail

echo.
echo [3/3] Resetting device ...
"%PYTHON%" mtk.py reset

popd
echo.
echo ============================================================
echo  Done. Unplug USB, then hold Power for 10-15 seconds.
echo  First boot can take 3-6 minutes.
echo ============================================================
pause
exit /b 0

:fail
popd
echo.
echo *** FLASH FAILED - do not boot. ***
echo Re-enter BROM mode and restore the stock boot/system.
pause
exit /b 1
