@echo off
setlocal
REM ============================================================
REM  FALLBACK: LineageOS Recovery 18.1 with rotation RIGHT.
REM  Use only if the primary image boots upside-down.
REM ============================================================
set IMG=%~dp0lineage-recovery-18.1-pbtab100-2g4-right.img
if not exist "%IMG%" (
  echo Missing lineage-recovery-18.1-pbtab100-2g4-right.img next to this script.
  pause
  exit /b 1
)
if "%MTK%"=="" set MTK=mtk.py

echo.
echo This writes the ROTATION RIGHT variant to RECOVERY.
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
