<#
.SYNOPSIS
  Re-sign a LazyKingdoms debug APK with the private local development key.

.DESCRIPTION
  The key directory must contain lazykingdoms-debug.p12 and password.txt.
  Supply it with -KeyDirectory or the LK_DEBUG_SIGNING_DIR environment variable.
  Never commit the key directory, its password or a machine-specific absolute path.

  apksigner needs JDK 17 or newer. The system default "java" on many Windows
  machines is still Java 8, so the script resolves a suitable JDK from (in order):
  -JavaHome, LK_JAVA_HOME, JAVA_HOME, java on PATH. Each candidate is probed with
  "java -version"; its major version must be >= 17. If none qualifies the script
  stops with a clear message instead of letting apksigner crash with an obscure
  class-version error. The chosen JDK is exported to child processes only.

  The script checks zipalign, signs with apksigner (v2/v3), verifies the
  certificate fingerprint and prints package metadata plus APK SHA-256.
  It refuses to overwrite an existing output and stops on a certificate mismatch.
  The keystore password is passed to apksigner via file: and is never printed.

.EXAMPLE
  $env:LK_DEBUG_SIGNING_DIR = '<private-key-directory>'
  $env:LK_JAVA_HOME = 'D:\ProgrammsAmir\Android\jdk-17'
  pwsh scripts/sign-dev-apk.ps1 -InputApk android/build/outputs/apk/debug/android-debug.apk `
      -OutputApk artifacts/LazyKingdoms-0.11.0-dev.apk `
      -ExpectedVersionName '0.11.0-dev' -ExpectedVersionCode 11
#>
[CmdletBinding()]
param(
    [Parameter(Mandatory = $true)][string]$InputApk,
    [Parameter(Mandatory = $true)][string]$OutputApk,
    [string]$KeyDirectory = $env:LK_DEBUG_SIGNING_DIR,
    [string]$JavaHome = $env:LK_JAVA_HOME,
    [string]$ExpectedCertSha256 = '4f31560abad81ef35415b9a78ec2ef64d109afdcf4cc0377a220e7b1f1dc1691',
    [string]$ExpectedPackage = 'com.niqzaz.lazykingdoms',
    [string]$ExpectedVersionName = '',
    [string]$ExpectedVersionCode = ''
)

$ErrorActionPreference = 'Stop'
$MinJavaMajor = 17

function Fail([string]$message) {
    Write-Error $message
    exit 1
}

# Runs a native executable without PowerShell 5 turning its stderr output into a
# terminating NativeCommandError. Returns exit code and captured lines.
function Invoke-Native([string]$exe, [string[]]$arguments) {
    $previous = $ErrorActionPreference
    $ErrorActionPreference = 'Continue'
    try {
        $lines = @(& $exe @arguments 2>&1 | ForEach-Object { $_.ToString() })
        $code = $LASTEXITCODE
    } finally {
        $ErrorActionPreference = $previous
    }
    return @{ ExitCode = $code; Lines = $lines; Text = ($lines -join "`n") }
}

function Get-JavaMajor([string]$javaExe) {
    try {
        $probe = Invoke-Native $javaExe @('-version')
        $match = [regex]::Match($probe.Text, 'version\s+"([^"]+)"')
        if (-not $match.Success) { return 0 }
        $version = $match.Groups[1].Value
        if ($version -match '^1\.(\d+)') { return [int]$Matches[1] }
        if ($version -match '^(\d+)') { return [int]$Matches[1] }
        return 0
    } catch {
        return 0
    }
}

function Resolve-Jdk([string]$explicitHome) {
    $candidates = New-Object System.Collections.Generic.List[string]
    foreach ($candidateDir in @($explicitHome, $env:LK_JAVA_HOME, $env:JAVA_HOME)) {
        if (-not [string]::IsNullOrWhiteSpace($candidateDir) -and -not $candidates.Contains($candidateDir)) { $candidates.Add($candidateDir) }
    }
    $javaOnPath = Get-Command java -ErrorAction SilentlyContinue
    if ($javaOnPath) {
        $binDir = Split-Path -Parent $javaOnPath.Source
        if ((Split-Path -Leaf $binDir) -ieq 'bin') {
            $pathJdkDir = Split-Path -Parent $binDir
            if (-not $candidates.Contains($pathJdkDir)) { $candidates.Add($pathJdkDir) }
        }
    }
    $tried = New-Object System.Collections.Generic.List[string]
    foreach ($candidateDir in $candidates) {
        $exe = Join-Path $candidateDir 'bin\java.exe'
        if (-not (Test-Path -LiteralPath $exe -PathType Leaf)) {
            $tried.Add("$candidateDir (no bin\java.exe)")
            continue
        }
        $major = Get-JavaMajor $exe
        if ($major -ge $MinJavaMajor) {
            return @{ Home = (Resolve-Path -LiteralPath $candidateDir).Path; Major = $major; Exe = $exe }
        }
        $tried.Add("$candidateDir (Java $major)")
    }
    if ($javaOnPath) {
        $major = Get-JavaMajor $javaOnPath.Source
        $tried.Add("java on PATH: $($javaOnPath.Source) (Java $major)")
    }
    if ($tried.Count -eq 0) { $tried.Add('no java candidates found') }
    Fail ("apksigner requires JDK $MinJavaMajor+. Tried: " + ($tried -join '; ') +
        ". Pass -JavaHome <jdk> or set LK_JAVA_HOME/JAVA_HOME to a JDK $MinJavaMajor+ installation.")
}

if ([string]::IsNullOrWhiteSpace($KeyDirectory)) {
    Fail 'Set -KeyDirectory or LK_DEBUG_SIGNING_DIR to the private key directory.'
}

$inApk = (Resolve-Path -LiteralPath $InputApk).Path
$output = [System.IO.Path]::GetFullPath($OutputApk)
if ($inApk -eq $output) { Fail 'Input and output APK must differ.' }
if (Test-Path -LiteralPath $output) { Fail "Output already exists: $output" }

$keyDir = (Resolve-Path -LiteralPath $KeyDirectory).Path
$keystore = Join-Path $keyDir 'lazykingdoms-debug.p12'
$passwordFile = Join-Path $keyDir 'password.txt'
foreach ($file in @($keystore, $passwordFile)) {
    if (-not (Test-Path -LiteralPath $file -PathType Leaf)) { Fail "Missing signing file: $file" }
}

$jdk = Resolve-Jdk $JavaHome
$env:JAVA_HOME = $jdk.Home
$env:PATH = (Join-Path $jdk.Home 'bin') + ';' + $env:PATH
Write-Host "JDK for apksigner: $($jdk.Home) (Java $($jdk.Major))"

$sdk = if ($env:ANDROID_HOME) { $env:ANDROID_HOME } elseif ($env:ANDROID_SDK_ROOT) { $env:ANDROID_SDK_ROOT } else { Join-Path $env:LOCALAPPDATA 'Android\Sdk' }
$buildTools = Get-ChildItem -LiteralPath (Join-Path $sdk 'build-tools') -Directory -ErrorAction Stop |
    Where-Object { $_.Name -match '^\d+(\.\d+)+$' } |
    Sort-Object { [version]$_.Name } -Descending | Select-Object -First 1
if ($null -eq $buildTools) { Fail 'No stable Android build-tools found.' }
$zipalign = Join-Path $buildTools.FullName 'zipalign.exe'
$apksigner = Join-Path $buildTools.FullName 'apksigner.bat'
$apkanalyzer = Join-Path $sdk 'cmdline-tools\latest\bin\apkanalyzer.bat'
foreach ($tool in @($zipalign, $apksigner)) {
    if (-not (Test-Path -LiteralPath $tool -PathType Leaf)) { Fail "Missing Android tool: $tool" }
}

$versionProbe = Invoke-Native $apksigner @('--version')
Write-Host "Build tools: $($buildTools.Name); apksigner $($versionProbe.Text.Trim())"
if ($versionProbe.ExitCode -ne 0 -or [string]::IsNullOrWhiteSpace($versionProbe.Text)) {
    Fail "apksigner could not start with Java $($jdk.Major) at $($jdk.Home): $($versionProbe.Text)"
}

$outputDir = Split-Path -Parent $output
if (-not (Test-Path -LiteralPath $outputDir)) { New-Item -ItemType Directory -Path $outputDir | Out-Null }

Write-Host 'Checking input alignment (4-byte, 16 KiB pages)...'
$alignIn = Invoke-Native $zipalign @('-c', '-P', '16', '4', $inApk)
if ($alignIn.ExitCode -ne 0) { Fail "Input APK is not aligned:`n$($alignIn.Text)" }

Write-Host 'Signing with the private development key...'
$sign = Invoke-Native $apksigner @('sign', '--ks', $keystore, '--ks-key-alias', 'lk-debug',
    '--ks-pass', "file:$passwordFile", '--v4-signing-enabled', 'false', '--out', $output, $inApk)
if ($sign.ExitCode -ne 0) { Fail "apksigner sign failed:`n$($sign.Text)" }

Write-Host 'Verifying signature, alignment and certificate...'
$verify = Invoke-Native $apksigner @('verify', '--verbose', '--print-certs', $output)
if ($verify.ExitCode -ne 0) { Fail "apksigner verify failed:`n$($verify.Text)" }
$verify.Lines | ForEach-Object { Write-Host $_ }
$v2Line = @($verify.Lines | Where-Object { $_ -match '^Verified using v2 scheme.*:\s*true\s*$' })
$v3Line = @($verify.Lines | Where-Object { $_ -match '^Verified using v3 scheme.*:\s*true\s*$' })
if ($v2Line.Count -eq 0 -or @($verify.Lines | Where-Object { $_ -match '^Verifies\s*$' }).Count -eq 0) {
    Fail 'APK is not verified with the v2 signature scheme.'
}
if ($v3Line.Count -eq 0) { Fail 'APK is not verified with the v3 signature scheme.' }
$certMatch = [regex]::Match($verify.Text, 'Signer[^:]*: certificate SHA-256 digest:\s*([0-9a-fA-F]{64})')
if (-not $certMatch.Success) { Fail 'Could not read signer certificate digest.' }
$cert = $certMatch.Groups[1].Value.ToLowerInvariant()
if ($cert -ne $ExpectedCertSha256.ToLowerInvariant()) {
    Fail "Certificate mismatch: $cert (expected $ExpectedCertSha256). Keep the old app and stop."
}
$alignOut = Invoke-Native $zipalign @('-c', '-P', '16', '4', $output)
if ($alignOut.ExitCode -ne 0) { Fail "Signed APK is not aligned:`n$($alignOut.Text)" }

$hash = (Get-FileHash -LiteralPath $output -Algorithm SHA256).Hash.ToLowerInvariant()
$size = (Get-Item -LiteralPath $output).Length
Write-Host ''
Write-Host "Output: $output"
Write-Host "Size: $size bytes"
Write-Host "SHA-256: $hash"
Write-Host "Certificate SHA-256: $cert (matches expected stable dev certificate)"

if (Test-Path -LiteralPath $apkanalyzer -PathType Leaf) {
    Write-Host ''
    $packageId = (Invoke-Native $apkanalyzer @('manifest', 'application-id', $output)).Text.Trim()
    $versionName = (Invoke-Native $apkanalyzer @('manifest', 'version-name', $output)).Text.Trim()
    $versionCode = (Invoke-Native $apkanalyzer @('manifest', 'version-code', $output)).Text.Trim()
    Write-Host "Package: $packageId"
    Write-Host "Version name: $versionName"
    Write-Host "Version code: $versionCode"
    if (-not [string]::IsNullOrWhiteSpace($ExpectedPackage) -and $packageId -ne $ExpectedPackage) {
        Fail "Package mismatch: $packageId (expected $ExpectedPackage)."
    }
    if (-not [string]::IsNullOrWhiteSpace($ExpectedVersionName) -and $versionName -ne $ExpectedVersionName) {
        Fail "versionName mismatch: $versionName (expected $ExpectedVersionName)."
    }
    if (-not [string]::IsNullOrWhiteSpace($ExpectedVersionCode) -and $versionCode -ne $ExpectedVersionCode) {
        Fail "versionCode mismatch: $versionCode (expected $ExpectedVersionCode)."
    }
} elseif (-not [string]::IsNullOrWhiteSpace($ExpectedVersionName) -or -not [string]::IsNullOrWhiteSpace($ExpectedVersionCode)) {
    Fail "apkanalyzer is missing, cannot verify expected version metadata: $apkanalyzer"
}
