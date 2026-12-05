@echo off
setlocal
REM ============================================================
REM  Flash TWRP 3.7.0 for Precision Biometric PBTAB100-2G4
REM  to the RECOVERY partition via MediaTek BROM (mtkclient).
REM ============================================================
REM  Set MTK to the full path of mtk.py, or run this file from
REM  inside your mtkclient folder. Example:
REM      set MTK=C:\tools\mtkclient\mtk.py
REM ============================================================
set IMG=%~dp0twrp-3.7.0-pbtab100-2g4.img
if not exist "%IMG%" (
  echo Missing "%IMG%"
  pause
  exit /b 1
)
if "%MTK%"=="" set MTK=mtk.py

echo.
echo This writes TWRP to the RECOVERY partition of a PBTAB100-2G4.
echo Android, boot and userdata are NOT touched.
echo Rollback: restore-stock-recovery-pbtab100-2g4.bat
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
