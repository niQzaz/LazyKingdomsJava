<#
.SYNOPSIS
  Re-sign a LazyKingdoms debug APK with the private local development key.

.DESCRIPTION
  The key directory must contain lazykingdoms-debug.p12 and password.txt.
  Supply it with -KeyDirectory or the LK_DEBUG_SIGNING_DIR environment variable.
  Never commit the key directory, its password or a machine-specific absolute path.

  The script checks zipalign, signs with apksigner (v2/v3), verifies the
  certificate fingerprint and prints package metadata plus APK SHA-256.
  It refuses to overwrite an existing output and stops on a certificate mismatch.

.EXAMPLE
  $env:LK_DEBUG_SIGNING_DIR = '<private-key-directory>'
  pwsh scripts/sign-dev-apk.ps1 -InputApk android/build/outputs/apk/debug/android-debug.apk `
      -OutputApk artifacts/LazyKingdoms-0.10.0-dev.apk
#>
[CmdletBinding()]
param(
    [Parameter(Mandatory = $true)][string]$InputApk,
    [Parameter(Mandatory = $true)][string]$OutputApk,
    [string]$KeyDirectory = $env:LK_DEBUG_SIGNING_DIR,
    [string]$ExpectedCertSha256 = '4f31560abad81ef35415b9a78ec2ef64d109afdcf4cc0377a220e7b1f1dc1691'
)

$ErrorActionPreference = 'Stop'

function Fail([string]$message) {
    Write-Error $message
    exit 1
}

if ([string]::IsNullOrWhiteSpace($KeyDirectory)) {
    Fail 'Set -KeyDirectory or LK_DEBUG_SIGNING_DIR to the private key directory.'
}

$input = (Resolve-Path -LiteralPath $InputApk).Path
$output = [System.IO.Path]::GetFullPath($OutputApk)
if ($input -eq $output) { Fail 'Input and output APK must differ.' }
if (Test-Path -LiteralPath $output) { Fail "Output already exists: $output" }

$keyDir = (Resolve-Path -LiteralPath $KeyDirectory).Path
$keystore = Join-Path $keyDir 'lazykingdoms-debug.p12'
$passwordFile = Join-Path $keyDir 'password.txt'
foreach ($file in @($keystore, $passwordFile)) {
    if (-not (Test-Path -LiteralPath $file -PathType Leaf)) { Fail "Missing signing file: $file" }
}

$sdk = if ($env:ANDROID_HOME) { $env:ANDROID_HOME } elseif ($env:ANDROID_SDK_ROOT) { $env:ANDROID_SDK_ROOT } else { Join-Path $env:LOCALAPPDATA 'Android\Sdk' }
$buildTools = Get-ChildItem -LiteralPath (Join-Path $sdk 'build-tools') -Directory -ErrorAction Stop |
    Sort-Object { [version]$_.Name } -Descending | Select-Object -First 1
if ($null -eq $buildTools) { Fail 'No Android build-tools found.' }
$zipalign = Join-Path $buildTools.FullName 'zipalign.exe'
$apksigner = Join-Path $buildTools.FullName 'apksigner.bat'
$apkanalyzer = Join-Path $sdk 'cmdline-tools\latest\bin\apkanalyzer.bat'
foreach ($tool in @($zipalign, $apksigner)) {
    if (-not (Test-Path -LiteralPath $tool -PathType Leaf)) { Fail "Missing Android tool: $tool" }
}

$outputDir = Split-Path -Parent $output
if (-not (Test-Path -LiteralPath $outputDir)) { New-Item -ItemType Directory -Path $outputDir | Out-Null }

Write-Host "Build tools: $($buildTools.Name)"
Write-Host 'Checking input alignment (4-byte, 16 KiB pages)...'
& $zipalign -c -P 16 4 $input
if ($LASTEXITCODE -ne 0) { Fail 'Input APK is not aligned.' }

Write-Host 'Signing with the private development key...'
& $apksigner sign --ks $keystore --ks-key-alias lk-debug --ks-pass "file:$passwordFile" `
    --v4-signing-enabled false --out $output $input
if ($LASTEXITCODE -ne 0) { Fail 'apksigner sign failed.' }

Write-Host 'Verifying signature, alignment and certificate...'
$verify = & $apksigner verify --verbose --print-certs $output 2>&1
if ($LASTEXITCODE -ne 0) { Fail "apksigner verify failed:`n$($verify -join "`n")" }
$verify | ForEach-Object { Write-Host $_ }
$certLine = ($verify | Select-String -Pattern 'Signer[^:]*: certificate SHA-256 digest:\s*([0-9a-fA-F]+)' | Select-Object -First 1)
if ($null -eq $certLine) { Fail 'Could not read signer certificate digest.' }
$cert = $certLine.Matches[0].Groups[1].Value.ToLowerInvariant()
if ($cert -ne $ExpectedCertSha256.ToLowerInvariant()) {
    Fail "Certificate mismatch: $cert (expected $ExpectedCertSha256). Keep the old app and stop."
}
& $zipalign -c -P 16 4 $output
if ($LASTEXITCODE -ne 0) { Fail 'Signed APK is not aligned.' }

$hash = (Get-FileHash -LiteralPath $output -Algorithm SHA256).Hash.ToLowerInvariant()
$size = (Get-Item -LiteralPath $output).Length
Write-Host ''
Write-Host "Output: $output"
Write-Host "Size: $size bytes"
Write-Host "SHA-256: $hash"
Write-Host "Certificate SHA-256: $cert (matches expected stable dev certificate)"
if (Test-Path -LiteralPath $apkanalyzer -PathType Leaf) {
    Write-Host ''
    & $apkanalyzer manifest application-id $output
    & $apkanalyzer manifest version-name $output
    & $apkanalyzer manifest version-code $output
}
