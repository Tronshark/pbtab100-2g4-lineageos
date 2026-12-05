@echo off
setlocal
REM ============================================================
REM  Restore the ORIGINAL stock recovery (full rollback).
REM  Undoes both TWRP and Lineage Recovery.
REM ============================================================
set IMG=%~dp0stock-recovery-pbtab100-2g4.img
if not exist "%IMG%" set IMG=%~dp0..\stock\recovery.img
if not exist "%IMG%" (
  echo Missing stock recovery image.
  echo Put stock-recovery-pbtab100-2g4.img next to this script, or keep
  echo the repo's stock\recovery.img in place.
  pause
  exit /b 1
)
if "%MTK%"=="" set MTK=mtk.py

echo.
echo This restores the original stock recovery partition.
echo Android, boot and userdata are NOT touched.
echo.
echo Steps: connect USB, then hold Power + Volume Up + Volume Down until BROM is detected.
echo.
pause

python "%MTK%" w recovery "%IMG%"
if errorlevel 1 (
  echo.
  echo Flash failed. Check mtkclient and that the tablet is in BROM mode.
  pause
  exit /b 1
)
echo.
echo Stock recovery restored.
pause
