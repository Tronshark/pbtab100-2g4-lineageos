@echo off
setlocal
title Flash no-warning LK - PBTAB100-2G4
echo ============================================================
echo   Flash unlock-warning-free lk
echo   Device: PBTAB100-2G4 (MT6739 / MT8765WB)
echo ------------------------------------------------------------
echo   Writes ONLY the "lk" partition (1 MiB).
echo   Does NOT touch boot / recovery / system / vendor / data.
echo   Stock rollback:  python mtk.py w lk stock\lk.img
echo ============================================================
echo.
echo 1. Power the tablet OFF completely.
echo 2. Hold Power + Vol Up + Vol Down together.
echo 3. Plug in USB while holding, keep holding 3-5 seconds.
echo 4. When Windows shows "MediaTek USB Port", the flash starts.
echo.
pause

if not defined MTKCLIENT set "MTKCLIENT=%USERPROFILE%\Downloads\mtkclient-main\mtkclient-main"
if not defined PYTHON set "PYTHON=python"
set "IMG=%~dp0lk-nowarn.img"
set "WANT=CF2E62EFC95F82FE43F58A9D8D9303BDFC9DE039E6B50243758C309F3074C607"

if not exist "%MTKCLIENT%\mtk.py" (
  echo ERROR: mtk.py not found in "%MTKCLIENT%"
  echo        Set MTKCLIENT to your mtkclient folder and run again.
  pause
  exit /b 1
)
if not exist "%IMG%" (
  echo ERROR: image not found: %IMG%
  pause
  exit /b 1
)

for /f "skip=1 tokens=* delims=" %%H in ('certutil -hashfile "%IMG%" SHA256 ^| findstr /v ":"') do set "GOT=%%H"
set "GOT=%GOT: =%"
echo Image SHA256: %GOT%
if /I not "%GOT%"=="%WANT%" (
  echo WARNING: checksum differs from the verified build.
  echo Expected: %WANT%
  choice /C YN /M "Flash anyway"
  if errorlevel 2 exit /b 1
)

echo.
echo Flashing lk...
pushd "%MTKCLIENT%"
"%PYTHON%" mtk.py w lk "%IMG%"
set "RC=%ERRORLEVEL%"
popd
echo.
echo Exit code: %RC%
echo.
echo If OK: unplug USB, then hold Power to boot.
echo If it stays in BROM: unplug USB (powers off), then hold Power.
echo.
echo Rollback to stock lk:
echo   python mtk.py w lk "%~dp0..\stock\lk.img"
pause
