@echo off
setlocal
REM ============================================================
REM  Flash the ported LineageOS Recovery 18.1 to the
REM  Precision Biometric PBTAB100-2G4 (MT6739 / MT8765WB).
REM  Writes ONLY the recovery partition - Android, boot and
REM  userdata are untouched.
REM ============================================================
REM  Set MTK to the full path of mtk.py, or run this file from
REM  inside your mtkclient folder.
REM ============================================================
set IMG=%~dp0lineage-recovery-18.1-pbtab100-2g4.img
if not exist "%IMG%" (
  echo Missing lineage-recovery-18.1-pbtab100-2g4.img next to this script.
  pause
  exit /b 1
)
if "%MTK%"=="" set MTK=mtk.py

echo.
echo This writes the PORTED LINEAGE RECOVERY (portrait / rotation LEFT).
echo To undo: restore-twrp-brom.bat or restore-stock-recovery-brom.bat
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
echo Done. Unplug, hold Volume Up + Power, choose Recovery (Volume Up), confirm (Volume Down).
pause
