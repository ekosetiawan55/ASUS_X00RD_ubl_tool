# Build Offline Unlock APK manually with the Android SDK (PowerShell port
# of build-apk.sh). Requires: JDK (javac/keytool), ANDROID_HOME or default
# SDK location. No Gradle / network required.
$ErrorActionPreference = 'Stop'

$Sdk = $env:ANDROID_HOME
if (-not $Sdk) { $Sdk = Join-Path $env:LOCALAPPDATA 'Android\Sdk' }
$BuildTools  = Join-Path $Sdk 'build-tools\35.0.0'
$PlatformJar = Join-Path $Sdk 'platforms\android-35\android.jar'
$Here = $PSScriptRoot
$Out  = Join-Path $Here 'build'
$Apk  = Join-Path $Here 'offline-unlock.apk'
$Keystore = $env:KEYSTORE_PATH
if (-not $Keystore) { $Keystore = Join-Path $HOME '.offline-unlock\debug.keystore' }
if ((-not (Test-Path $Keystore)) -and (Test-Path (Join-Path $Here 'debug.keystore'))) {
    $Keystore = Join-Path $Here 'debug.keystore'
}

if (Test-Path $Out) { Remove-Item $Out -Recurse -Force }
New-Item -ItemType Directory -Force (Join-Path $Out 'classes') | Out-Null

Write-Host '>> javac'
$sources = Get-ChildItem (Join-Path $Here 'src') -Recurse -Filter '*.java' | ForEach-Object FullName
$sourcesFile = Join-Path $Out 'sources.txt'
$sources | Set-Content -Encoding Ascii $sourcesFile
& javac -source 8 -target 8 -cp $PlatformJar -d (Join-Path $Out 'classes') "@$sourcesFile"
if ($LASTEXITCODE -ne 0) { throw "javac gagal (exit $LASTEXITCODE)" }

Write-Host '>> d8'
$classFiles = Get-ChildItem (Join-Path $Out 'classes') -Recurse -Filter '*.class' | ForEach-Object FullName
& (Join-Path $BuildTools 'd8.bat') --lib $PlatformJar --output $Out @classFiles
if ($LASTEXITCODE -ne 0) { throw "d8 gagal (exit $LASTEXITCODE)" }

Write-Host '>> aapt2 compile + link'
& (Join-Path $BuildTools 'aapt2.exe') compile --dir (Join-Path $Here 'res') -o (Join-Path $Out 'res.zip')
if ($LASTEXITCODE -ne 0) { throw "aapt2 compile gagal (exit $LASTEXITCODE)" }
& (Join-Path $BuildTools 'aapt2.exe') link `
    -o (Join-Path $Out 'base.apk') `
    -I $PlatformJar `
    -R (Join-Path $Out 'res.zip') `
    --auto-add-overlay `
    --manifest (Join-Path $Here 'AndroidManifest.xml') `
    --min-sdk-version 23
if ($LASTEXITCODE -ne 0) { throw "aapt2 link gagal (exit $LASTEXITCODE)" }

Add-Type -AssemblyName System.IO.Compression.FileSystem
$baseApk = Join-Path $Out 'base.apk'
$zip = [System.IO.Compression.ZipFile]::Open($baseApk, 'Update')
try {
    [System.IO.Compression.ZipFileExtensions]::CreateEntryFromFile(
        $zip, (Join-Path $Out 'classes.dex'), 'classes.dex') | Out-Null
} finally { $zip.Dispose() }
Move-Item $baseApk (Join-Path $Out 'unsigned.apk') -Force

Write-Host '>> sign'
if (-not (Test-Path $Keystore)) {
    New-Item -ItemType Directory -Force (Split-Path $Keystore) | Out-Null
    & keytool -genkeypair -keystore $Keystore -alias androiddebugkey `
        -keyalg RSA -keysize 2048 -validity 10000 `
        -storepass android -keypass android `
        -dname 'CN=Offline Unlock Dev, O=Dev, L=ID, C=ID'
    if ($LASTEXITCODE -ne 0) { throw "keytool gagal (exit $LASTEXITCODE)" }
}
& (Join-Path $BuildTools 'apksigner.bat') sign `
    --ks $Keystore --ks-pass pass:android --key-pass pass:android `
    --out $Apk (Join-Path $Out 'unsigned.apk')
if ($LASTEXITCODE -ne 0) { throw "apksigner sign gagal (exit $LASTEXITCODE)" }

Write-Host '>> verify'
& (Join-Path $BuildTools 'apksigner.bat') verify --verbose $Apk
if ($LASTEXITCODE -ne 0) { throw "apksigner verify gagal (exit $LASTEXITCODE)" }
& (Join-Path $BuildTools 'aapt.exe') dump badging $Apk | Select-Object -First 5
Write-Host "Built: $Apk"
