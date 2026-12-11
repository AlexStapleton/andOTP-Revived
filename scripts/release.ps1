<#
.SYNOPSIS
    Build, test, align, sign and verify a release APK of andOTP-Revived (Windows / PowerShell).

.DESCRIPTION
    1. Runs the unit tests and builds the fdroid release (unsigned).
    2. Aligns the APK with zipalign.
    3. Signs it with your release key. apksigner asks for the keystore password itself;
       this script never sees, stores or logs it.
    4. Verifies the signature and checks that the signing certificate is the expected one,
       so an update can never be signed with the wrong key (Android would refuse to install it).

    The signed APK is written to release\andOTP-revived-<version>.apk.

.EXAMPLE
    .\scripts\release.ps1
.EXAMPLE
    .\scripts\release.ps1 -Keystore D:\keys\andotp-release.jks
#>
param(
    # Release keystore. Keep it outside the repository, and backed up.
    [string]$Keystore = (Join-Path $env:USERPROFILE 'andotp-release.jks'),
    [string]$KeyAlias = 'andotp',

    # SHA-256 digest of the release signing certificate (public information: it is in every
    # signed APK). Every release must be signed with this certificate, otherwise installed copies
    # cannot be updated. Pass -ExpectedCertSha256 '' only when deliberately creating a new key.
    [string]$ExpectedCertSha256 = '84f9fb04572ebb02740bc6f88145e90b30c10ad1fb619d6cda29f3e98fe882a9',

    [switch]$SkipTests
)

$ErrorActionPreference = 'Stop'
$repo = Split-Path -Parent $PSScriptRoot
Set-Location $repo

function Fail([string]$message) {
    Write-Host "ERROR: $message" -ForegroundColor Red
    exit 1
}

# --- Toolchain -------------------------------------------------------------------------------
if (-not $env:JAVA_HOME -or -not (Test-Path (Join-Path $env:JAVA_HOME 'bin\java.exe'))) {
    $env:JAVA_HOME = 'C:\Program Files\Android\Android Studio\jbr'
}
if (-not (Test-Path (Join-Path $env:JAVA_HOME 'bin\java.exe'))) {
    Fail "No JDK found. Install Android Studio or set JAVA_HOME."
}

if (-not $env:ANDROID_HOME) {
    $env:ANDROID_HOME = Join-Path $env:LOCALAPPDATA 'Android\Sdk'
}
$buildToolsRoot = Join-Path $env:ANDROID_HOME 'build-tools'
if (-not (Test-Path $buildToolsRoot)) {
    Fail "Android SDK not found at $env:ANDROID_HOME. Set ANDROID_HOME."
}
$buildTools = Get-ChildItem $buildToolsRoot -Directory |
    Where-Object { $_.Name -match '^\d+(\.\d+)*$' } |
    Sort-Object { [version]$_.Name } -Descending |
    Select-Object -First 1
if (-not $buildTools) {
    Fail "No Android build-tools installed (SDK Manager > SDK Tools > Android SDK Build-Tools)."
}
$zipalign  = Join-Path $buildTools.FullName 'zipalign.exe'
$apksigner = Join-Path $buildTools.FullName 'apksigner.bat'

if (-not (Test-Path $Keystore)) {
    Fail "Keystore not found: $Keystore"
}

Write-Host "JDK:         $env:JAVA_HOME"
Write-Host "Build-tools: $($buildTools.FullName)"
Write-Host "Keystore:    $Keystore"

# --- Build -----------------------------------------------------------------------------------
$tasks = @('assembleFdroidRelease')
if (-not $SkipTests) { $tasks = @('test') + $tasks }

& .\gradlew.bat @tasks --console=plain
if ($LASTEXITCODE -ne 0) { Fail "Gradle build failed." }

$outDir = 'app\build\outputs\apk\fdroid\release'
$unsigned = Join-Path $outDir 'app-fdroid-release-unsigned.apk'
$metadata = Get-Content (Join-Path $outDir 'output-metadata.json') -Raw | ConvertFrom-Json
$version = $metadata.elements[0].versionName
if (-not $version) { Fail "Could not read the version from output-metadata.json." }

# --- Align and sign --------------------------------------------------------------------------
$aligned = Join-Path $outDir 'andotp-aligned.apk'
& $zipalign -p -f 4 $unsigned $aligned
if ($LASTEXITCODE -ne 0) { Fail "zipalign failed." }

New-Item -ItemType Directory -Force -Path 'release' | Out-Null
$signed = Join-Path 'release' "andOTP-revived-$version.apk"

Write-Host ""
Write-Host "Signing $signed - apksigner will now ask for the keystore password." -ForegroundColor Cyan
& $apksigner sign --ks $Keystore --ks-key-alias $KeyAlias --out $signed $aligned
if ($LASTEXITCODE -ne 0) { Fail "Signing failed." }

# --- Verify ----------------------------------------------------------------------------------
$verify = & $apksigner verify --print-certs $signed 2>&1 | Out-String
if ($LASTEXITCODE -ne 0) {
    Remove-Item $signed -Force
    Fail "Signature verification failed:`n$verify"
}

$digest = [regex]::Match($verify, 'Signer #1 certificate SHA-256 digest: ([0-9a-f]+)').Groups[1].Value
if ($ExpectedCertSha256 -and $digest -ne $ExpectedCertSha256) {
    Remove-Item $signed -Force
    Fail "Signed with the wrong certificate ($digest), expected $ExpectedCertSha256. The APK was deleted."
}

Write-Host ""
Write-Host "Release ready: $(Resolve-Path $signed)" -ForegroundColor Green
Write-Host "Version:       $version"
Write-Host "Certificate:   $digest"
