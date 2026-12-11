[CmdletBinding()]
param(
    [string]$SigningConfig = (Join-Path ([Environment]::GetFolderPath('UserProfile')) '.codex/signing/garmentiva-candidate/signing.local.json')
)
$ErrorActionPreference = 'Stop'
if (-not $IsWindows) { throw 'This local credential workflow requires Windows DPAPI.' }
if (-not $env:JAVA_HOME) { throw 'Set JAVA_HOME to JDK 17 first.' }
$repo = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..'))
$config = Get-Content -LiteralPath $SigningConfig -Raw | ConvertFrom-Json
if ($config.schema -ne 1 -or $config.applicationId -ne 'com.garmentiva.app' -or $config.state -ne 'ready' -or $config.purpose -ne 'LOCAL_CANDIDATE_NOT_REGISTERED_WITH_ANY_STORE') {
    throw 'Not a complete Garmentiva candidate signing configuration.'
}
$keyPath = [IO.Path]::GetFullPath($config.keystorePath)
if (-not (Test-Path -LiteralPath $keyPath -PathType Leaf) -or $keyPath.StartsWith($repo + [IO.Path]::DirectorySeparatorChar, [StringComparison]::OrdinalIgnoreCase)) {
    throw 'A candidate keystore outside the checkout is required.'
}
if ((Get-FileHash -LiteralPath $config.certificatePath -Algorithm SHA256).Hash.ToLowerInvariant() -ne $config.certificateSha256) {
    throw 'Public certificate fingerprint does not match the candidate record.'
}
$secure = ConvertTo-SecureString $config.passwordDpapi
$names = @('GARMENTIVA_KEYSTORE_PATH','GARMENTIVA_KEY_ALIAS','GARMENTIVA_KEYSTORE_PASSWORD','GARMENTIVA_KEY_PASSWORD')
$previous = @{}
foreach ($name in $names) { $previous[$name] = [Environment]::GetEnvironmentVariable($name, 'Process') }
$logDir = Join-Path $repo 'app/build/release-candidate'
$null = New-Item -ItemType Directory -Path $logDir -Force
$out = Join-Path $repo 'deliverables/android/release-candidate'
$null = New-Item -ItemType Directory -Path $out -Force
Push-Location $repo
try {
    [Environment]::SetEnvironmentVariable('GARMENTIVA_KEYSTORE_PATH', $keyPath, 'Process')
    [Environment]::SetEnvironmentVariable('GARMENTIVA_KEY_ALIAS', $config.alias, 'Process')
    $password = [Net.NetworkCredential]::new('', $secure).Password
    [Environment]::SetEnvironmentVariable('GARMENTIVA_KEYSTORE_PASSWORD', $password, 'Process')
    [Environment]::SetEnvironmentVariable('GARMENTIVA_KEY_PASSWORD', $password, 'Process')
    # A single-use Gradle process exits after this build, instead of retaining credentials in a shared daemon.
    & ./gradlew.bat '-PgarmentivaSigning=true' '-Pkotlin.compiler.execution.strategy=in-process' :app:assembleRelease --no-daemon --max-workers=2 --console=plain *> (Join-Path $logDir 'build.log')
    if ($LASTEXITCODE -ne 0) { throw 'Signed candidate build failed. Inspect app/build/release-candidate/build.log.' }
    $apk = Join-Path $repo 'app/build/outputs/apk/release/app-release.apk'
    $sdk = if ($env:ANDROID_HOME) { $env:ANDROID_HOME } elseif ($env:ANDROID_SDK_ROOT) { $env:ANDROID_SDK_ROOT } else { Join-Path $env:LOCALAPPDATA 'Android/Sdk' }
    & python (Join-Path $PSScriptRoot 'verify_release_candidate.py') --apk $apk --sdk $sdk --expected-certificate $config.certificateSha256 --output (Join-Path $out 'candidate-verification.json')
    if ($LASTEXITCODE -ne 0) { throw 'Candidate artifact verification failed; no candidate was delivered.' }
    Copy-Item -LiteralPath $apk -Destination (Join-Path $out 'Garmentiva-local-signing-candidate.apk')
    Copy-Item -LiteralPath $config.certificatePath -Destination (Join-Path $out 'candidate-public-certificate.der')
    Write-Output 'Verified local signing candidate created. Product release gates remain open; no store upload occurred.'
} finally {
    foreach ($name in $names) { [Environment]::SetEnvironmentVariable($name, $previous[$name], 'Process') }
    $password = $null
    $secure.Dispose()
    Pop-Location
}
