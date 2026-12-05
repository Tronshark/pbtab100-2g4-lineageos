@echo off
setlocal
REM ============================================================
REM  Restore the ORIGINAL stock recovery of the PBTAB100-2G4.
REM  Use this to undo the TWRP port.
REM ============================================================
REM  Set MTK to the full path of mtk.py, or run this file from
REM  inside your mtkclient folder.
REM ============================================================
set IMG=%~dp0stock-recovery-pbtab100-2g4.img
if not exist "%IMG%" set IMG=%~dp0..\stock\recovery.img
if not exist "%IMG%" (
  echo Missing stock recovery image.
  echo Put stock-recovery-pbtab100-2g4.img next to this script,
  echo or keep the repo's stock\recovery.img in place.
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
