@echo off
setlocal
title Dump stock partitions - PBTAB100-2G4
echo ============================================================
echo   Dumps stock partitions from the device via mtkclient BROM.
echo   No root and no custom recovery required.
echo ============================================================
echo.
echo   Tablet must be OFF, then plug USB in with no buttons held.
echo   Output goes to .\dump\ next to this script.
echo   A full dump needs ~4 GB of free disk space.
echo.
pause

if not defined MTKCLIENT set "MTKCLIENT=%USERPROFILE%\Downloads\mtkclient-main\mtkclient-main"
if not defined PYTHON set "PYTHON=python"

if not exist "%MTKCLIENT%\mtk.py" (
  echo ERROR: mtk.py not found in "%MTKCLIENT%"
  pause
  exit /b 1
)

set "OUT=%~dp0..\dump"
if not exist "%OUT%" mkdir "%OUT%"

pushd "%MTKCLIENT%"

echo.
echo [1/2] Small critical partitions ...
for %%P in (boot recovery dtbo logo lk lk2 boot_para para frp metadata nvram nvdata nvcfg persist seccfg proinfo) do (
  echo --- %%P ---
  "%PYTHON%" mtk.py r %%P "%OUT%\%%P.img"
)

echo.
echo [2/2] Large partitions (vendor 552 MiB, system 2.5 GiB) ...
"%PYTHON%" mtk.py r vendor "%OUT%\vendor.img"
"%PYTHON%" mtk.py r system "%OUT%\system.img"

popd
echo.
echo Done. Files are in "%OUT%".
echo Create checksums with:  certutil -hashfile file.img SHA256
pause
