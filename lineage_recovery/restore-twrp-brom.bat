@echo off
setlocal
REM ============================================================
REM  Restore the working TWRP 3.7 port (undo Lineage Recovery).
REM ============================================================
set IMG=%~dp0recovery-twrp-pbtab100-2g4.img
if not exist "%IMG%" set IMG=%~dp0twrp-3.7.0-pbtab100-2g4.img
if not exist "%IMG%" set IMG=%~dp0..\twrp\twrp-3.7.0-pbtab100-2g4.img
if not exist "%IMG%" (
  echo Missing TWRP image.
  echo Put twrp-3.7.0-pbtab100-2g4.img next to this script, or keep
  echo the repo's twrp\twrp-3.7.0-pbtab100-2g4.img in place.
  pause
  exit /b 1
)
if "%MTK%"=="" set MTK=mtk.py

echo.
echo This restores the TWRP 3.7 port to RECOVERY.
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
echo TWRP restored.
pause
