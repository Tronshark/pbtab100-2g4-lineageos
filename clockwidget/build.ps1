# Build the Clock Widget screen saver APK using the installed Android SDK
# (no Gradle required).  Produces clockwidget\clockwidget.apk.
$ErrorActionPreference = "Stop"

$root = Split-Path -Parent $MyInvocation.MyCommand.Path
$app  = Join-Path $root "app"
$build = Join-Path $root "build"

$sdk = "C:\Users\Ravivarma\AppData\Local\Android\Sdk"
if (!(Test-Path $sdk)) { throw "Android SDK not found at $sdk" }
$bt = Join-Path $sdk "build-tools\30.0.3"
$aapt     = Join-Path $bt "aapt.exe"
$d8Jar    = Join-Path $bt "lib\d8.jar"
$zipalign = Join-Path $bt "zipalign.exe"
$apksigner = Join-Path $bt "apksigner.bat"
$androidJar = Join-Path $sdk "platforms\android-30\android.jar"

$jdk = "C:\Program Files\Eclipse Adoptium\jdk-17.0.5.8-hotspot"
if (!(Test-Path $jdk)) { $jdk = (Get-Command javac).Source | Split-Path -Parent | Split-Path -Parent }
$java    = Join-Path $jdk "bin\java.exe"
$javac   = Join-Path $jdk "bin\javac.exe"
$keytool = Join-Path $jdk "bin\keytool.exe"

foreach ($p in @($aapt, $d8Jar, $zipalign, $apksigner, $androidJar, $java, $javac, $keytool)) {
    if (!(Test-Path $p)) { throw "missing build tool: $p" }
}

Write-Host "=== clean ==="
if (Test-Path $build) { Remove-Item $build -Recurse -Force }
$gen = Join-Path $build "gen"
$obj = Join-Path $build "obj"
$dex = Join-Path $build "dex"
New-Item -ItemType Directory -Path $gen, $obj, $dex -Force | Out-Null

$manifest = Join-Path $app "AndroidManifest.xml"
$res      = Join-Path $app "res"

Write-Host "=== aapt: generate R.java ==="
& $aapt package -f -m -J $gen -M $manifest -S $res -I $androidJar --min-sdk-version 21 --target-sdk-version 30
if ($LASTEXITCODE -ne 0) { throw "aapt R.java step failed" }

Write-Host "=== javac ==="
$sources = @()
$sources += Get-ChildItem -Path (Join-Path $app "src") -Recurse -Filter *.java | ForEach-Object { $_.FullName }
$sources += Get-ChildItem -Path $gen -Recurse -Filter *.java | ForEach-Object { $_.FullName }
& $javac -source 1.8 -target 1.8 -bootclasspath $androidJar -classpath $androidJar -d $obj $sources
if ($LASTEXITCODE -ne 0) { throw "javac failed" }

Write-Host "=== d8: dex ==="
$classes = Get-ChildItem -Path $obj -Recurse -Filter *.class | ForEach-Object { $_.FullName }
& $java -cp $d8Jar com.android.tools.r8.D8 --lib $androidJar --min-api 21 --output $dex $classes
if ($LASTEXITCODE -ne 0) { throw "d8 failed" }

Write-Host "=== aapt: package resources ==="
$apkU = Join-Path $build "app.unsigned.apk"
& $aapt package -f -M $manifest -S $res -I $androidJar -F $apkU --min-sdk-version 21 --target-sdk-version 30
if ($LASTEXITCODE -ne 0) { throw "aapt package failed" }

Write-Host "=== add classes.dex ==="
Copy-Item (Join-Path $dex "classes.dex") (Join-Path $build "classes.dex") -Force
Push-Location $build
try {
    & $aapt add app.unsigned.apk classes.dex
    if ($LASTEXITCODE -ne 0) { throw "aapt add dex failed" }
} finally {
    Pop-Location
}

Write-Host "=== zipalign ==="
$aligned = Join-Path $build "app.aligned.apk"
& $zipalign -f 4 $apkU $aligned
if ($LASTEXITCODE -ne 0) { throw "zipalign failed" }

Write-Host "=== sign ==="
$ks = Join-Path $root "debug.keystore"
if (!(Test-Path $ks)) {
    & $keytool -genkeypair -keystore $ks -storepass android -keypass android `
        -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 `
        -dname "CN=Android Debug,O=Android,C=US"
    if ($LASTEXITCODE -ne 0) { throw "keytool failed" }
}
$outApk = Join-Path $root "clockwidget.apk"
if (Test-Path $outApk) { Remove-Item $outApk -Force }
& $apksigner sign --ks $ks --ks-pass pass:android --key-pass pass:android `
    --ks-key-alias androiddebugkey --out $outApk $aligned
if ($LASTEXITCODE -ne 0) { throw "apksigner failed" }

& $apksigner verify --print-certs $outApk
if ($LASTEXITCODE -ne 0) { throw "apk verification failed" }

Write-Host ""
Write-Host ("APK: {0}  ({1:N0} bytes)" -f $outApk, (Get-Item $outApk).Length)
