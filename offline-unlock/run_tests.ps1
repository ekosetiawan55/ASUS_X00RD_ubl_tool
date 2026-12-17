# One-command verification (PowerShell port of run_tests.sh):
# Python tests + JVM test + APK build.
$ErrorActionPreference = 'Stop'
$Here = $PSScriptRoot
$Tmp = Join-Path $env:TEMP 'offline-unlock-tests'
New-Item -ItemType Directory -Force $Tmp | Out-Null

function Invoke-Step([string]$File, [string[]]$ArgList) {
    Write-Host ">> $File $($ArgList -join ' ')"
    & $File @ArgList
    if ($LASTEXITCODE -ne 0) { throw "$File gagal (exit $LASTEXITCODE)" }
}

Write-Host '== Python unit tests =='
Invoke-Step 'python' @('-m', 'unittest', 'discover', '-s', $Here, '-v')

Write-Host '== Python fuzz (forged ISNs + mutations) =='
Invoke-Step 'python' @((Join-Path $Here 'fuzz_test.py'))

Write-Host '== JVM host test (Java crypto core) =='
$src = Join-Path $Here 'android\src\com\example\offlineunlock'
Invoke-Step 'javac' @('-d', $Tmp,
    (Join-Path $src 'SignatureForge.java'),
    (Join-Path $src 'VariantConfig.java'),
    (Join-Path $Here 'android\tests\TestSignatureForge.java'))
Invoke-Step 'java' @('-cp', $Tmp, 'TestSignatureForge')

Write-Host '== Android APK build =='
& (Join-Path $Here 'android\build-apk.ps1')
if ($LASTEXITCODE -ne 0) { throw "build-apk.ps1 gagal (exit $LASTEXITCODE)" }

Write-Host 'ALL CHECKS PASSED'
