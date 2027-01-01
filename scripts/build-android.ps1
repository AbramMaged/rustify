<#
.SYNOPSIS
Cross-compiles `crates/rustify-mobile` (`librustify_mobile.so` for arm64-v8a) and assembles the Android APK.

.EXAMPLE
.\scripts\build-android.ps1
.\scripts\build-android.ps1 -DebugRust
.\scripts\build-android.ps1 -Install
#>
[CmdletBinding()]
param(
    [switch]$DebugRust,
    [switch]$ReleaseApk,
    [switch]$Install
)

$ErrorActionPreference = 'Continue'
$repo = Split-Path -Parent $PSScriptRoot
$androidDir = Join-Path $repo 'mobile\android'
$jniDir = Join-Path $androidDir 'app\src\main\jniLibs\arm64-v8a'

$base = Join-Path $env:LOCALAPPDATA 'Android'
if (-not $env:ANDROID_HOME) { $env:ANDROID_HOME = Join-Path $base 'Sdk' }
$env:ANDROID_SDK_ROOT = $env:ANDROID_HOME

$jdk21 = Join-Path $base 'jdk-21'
if (Test-Path (Join-Path $jdk21 'bin\java.exe')) {
    $env:JAVA_HOME = $jdk21
}

if (-not $env:ANDROID_NDK_HOME) {
    $ndkRoot = Join-Path $env:ANDROID_HOME 'ndk'
    $latestNdk = Get-ChildItem $ndkRoot -Directory -ErrorAction SilentlyContinue | Sort-Object Name -Descending | Select-Object -First 1
    if ($latestNdk) { $env:ANDROID_NDK_HOME = $latestNdk.FullName }
}

if (-not ($env:ANDROID_NDK_HOME -and (Test-Path $env:ANDROID_NDK_HOME))) {
    throw "Android NDK not found under $env:ANDROID_HOME\ndk"
}

$toolchain = Join-Path $env:ANDROID_NDK_HOME 'toolchains\llvm\prebuilt\windows-x86_64\bin'
$cc = Join-Path $toolchain 'aarch64-linux-android26-clang.cmd'
$ar = Join-Path $toolchain 'llvm-ar.exe'
if (-not (Test-Path $cc)) { throw "Missing NDK clang: $cc" }

$env:CC_aarch64_linux_android = $cc
$env:AR_aarch64_linux_android = $ar
$env:CARGO_TARGET_AARCH64_LINUX_ANDROID_LINKER = $cc
$env:CARGO_TARGET_AARCH64_LINUX_ANDROID_AR = $ar

Write-Host "== Building librustify_mobile.so (aarch64-linux-android)..."
$cargoArgs = @('build', '--locked', '--target', 'aarch64-linux-android', '-p', 'rustify-mobile')
$profile = if ($DebugRust) { 'debug' } else { $cargoArgs += '--release'; 'release' }

Push-Location $repo
try {
    & cargo @cargoArgs
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
} finally {
    Pop-Location
}

$builtSo = Join-Path $repo "target\aarch64-linux-android\$profile\librustify_mobile.so"
if (-not (Test-Path $builtSo)) { throw "Missing built library: $builtSo" }

New-Item -ItemType Directory -Force -Path $jniDir | Out-Null
Copy-Item -LiteralPath $builtSo -Destination (Join-Path $jniDir 'librustify_mobile.so') -Force

# Ship libc++_shared.so if linked dynamically.
$readelf = Join-Path $toolchain 'llvm-readelf.exe'
if (Test-Path $readelf) {
    $needed = & $readelf --needed-libs $builtSo
    if ("$needed" -match 'libc\+\+_shared\.so') {
        $cxx = Join-Path $env:ANDROID_NDK_HOME 'toolchains\llvm\prebuilt\windows-x86_64\sysroot\usr\lib\aarch64-linux-android\libc++_shared.so'
        if (Test-Path $cxx) { Copy-Item -LiteralPath $cxx -Destination $jniDir -Force }
    }
}

$gradleTask = if ($ReleaseApk) { 'assembleRelease' } else { 'assembleDebug' }
$gradlew = Join-Path $androidDir 'gradlew.bat'
if (-not (Test-Path $gradlew)) {
    throw "Missing Gradle wrapper at $gradlew"
}

Write-Host "== Running Gradle $gradleTask..."
& $gradlew -p $androidDir --console=plain $gradleTask
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

$apkPath = if ($ReleaseApk) {
    Join-Path $androidDir 'app\build\outputs\apk\release\app-release-unsigned.apk'
} else {
    Join-Path $androidDir 'app\build\outputs\apk\debug\app-debug.apk'
}
Write-Host "== APK ready: $apkPath"

if ($Install) {
    $adb = Join-Path $env:ANDROID_HOME 'platform-tools\adb.exe'
    if (-not (Test-Path $adb)) { throw "adb not found at $adb" }
    & $adb install -r $apkPath
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
}
