[CmdletBinding()]
param(
    [string]$SigningConfig = (Join-Path ([Environment]::GetFolderPath('UserProfile')) '.codex/signing/garmentiva-candidate/signing.local.json'),
    [ValidateSet('Offline','Lat')][string]$Target = 'Offline',
    [string]$CommercialLwaClientId = '',
    [string]$LatBaseUri = '',
    [switch]$IncludeLatChecks,
    [string]$LatPilotPermitFile = '',
    [switch]$OfflineDependencies,
    [switch]$ValidateSources
)
$ErrorActionPreference = 'Stop'
if (-not $IsWindows) { throw 'This local credential workflow requires Windows DPAPI.' }
if (-not $env:JAVA_HOME) { throw 'Set JAVA_HOME to JDK 17 first.' }
if ($IncludeLatChecks -and $Target -ne 'Lat') { throw 'Main-package instrumentation requires Target Lat.' }
if ($LatPilotPermitFile -and ($Target -ne 'Lat' -or $IncludeLatChecks)) { throw 'Pilot checkout requires a separate LAT artifact; default no-checkout instrumentation is separate.' }
$repo = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..'))
$config = Get-Content -LiteralPath $SigningConfig -Raw | ConvertFrom-Json
$pilot = $null
if ($LatPilotPermitFile) {
    $permitPath = [IO.Path]::GetFullPath($LatPilotPermitFile)
    if ($permitPath.StartsWith($repo + [IO.Path]::DirectorySeparatorChar, [StringComparison]::OrdinalIgnoreCase)) { throw 'Private pilot permit must remain outside Git.' }
    $pilot = Get-Content -LiteralPath $permitPath -Raw | ConvertFrom-Json
    $remaining = $pilot.expires_at - [DateTimeOffset]::UtcNow.ToUnixTimeSeconds()
    if ($pilot.scope -ne 'REVIEWED_BOUND_LAT_CHECKOUT' -or $pilot.account_sha256 -notmatch '^[a-f0-9]{64}$' -or
        $pilot.sdk_customer_sha256 -notmatch '^[a-f0-9]{64}$' -or $pilot.binding_postread_verified -ne $true -or
        $remaining -le 0 -or $remaining -gt 604800) { throw 'Complete reviewed and bound expiring pilot permit required.' }
}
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
if ($Target -eq 'Lat') {
    $logDir = Join-Path $repo 'app/build/lat-candidate'
    $out = Join-Path $repo 'deliverables/android/lat-candidate'
    $null = New-Item -ItemType Directory -Path $logDir -Force
}
$null = New-Item -ItemType Directory -Path $out -Force
Push-Location $repo
try {
    [Environment]::SetEnvironmentVariable('GARMENTIVA_KEYSTORE_PATH', $keyPath, 'Process')
    [Environment]::SetEnvironmentVariable('GARMENTIVA_KEY_ALIAS', $config.alias, 'Process')
    $password = [Net.NetworkCredential]::new('', $secure).Password
    [Environment]::SetEnvironmentVariable('GARMENTIVA_KEYSTORE_PASSWORD', $password, 'Process')
    [Environment]::SetEnvironmentVariable('GARMENTIVA_KEY_PASSWORD', $password, 'Process')
    # A single-use Gradle process exits after this build, instead of retaining credentials in a shared daemon.
    $buildArguments = @('-PgarmentivaSigning=true', '-Pkotlin.compiler.execution.strategy=in-process', '-Pkotlin.incremental=false', '--no-daemon', '--max-workers=2', '--console=plain')
    if ($OfflineDependencies) { $buildArguments += '--offline' }
    if ($ValidateSources) { $buildArguments += @(':core:test', ':amazon-iap:testDebugUnitTest', ':app:assembleQa') }
    if ($Target -eq 'Lat') {
        $buildArguments += @(':app:assembleLat', "-PgarmentivaCommercialLwaClientId=$CommercialLwaClientId", "-PgarmentivaCommercialLatBaseUri=$LatBaseUri")
        if ($pilot) { $buildArguments += @("-PgarmentivaLatPilotAccount=$($pilot.account_sha256)", "-PgarmentivaLatPilotCustomerHash=$($pilot.sdk_customer_sha256)", "-PgarmentivaLatPilotExpires=$($pilot.expires_at)") }
        if ($IncludeLatChecks) { $buildArguments += @('-PcommercialLatTesting=true', ':app:assembleLatAndroidTest') }
        if ($ValidateSources) { $buildArguments += ':app:lintLat' }
    } else { $buildArguments += ':app:assembleRelease' }
    & ./gradlew.bat @buildArguments *> (Join-Path $logDir 'build.log')
    if ($LASTEXITCODE -ne 0) { throw "Signed candidate build failed. Inspect $logDir/build.log." }
    $apk = Join-Path $repo 'app/build/outputs/apk/release/app-release.apk'
    $artifactName = 'Garmentiva-local-signing-candidate.apk'
    if ($Target -eq 'Lat') { $apk = Join-Path $repo 'app/build/outputs/apk/lat/app-lat.apk'; $artifactName = 'Garmentiva-lat-candidate.apk' }
    $sdk = if ($env:ANDROID_HOME) { $env:ANDROID_HOME } elseif ($env:ANDROID_SDK_ROOT) { $env:ANDROID_SDK_ROOT } else { Join-Path $env:LOCALAPPDATA 'Android/Sdk' }
    $verifyArguments = @((Join-Path $PSScriptRoot 'verify_release_candidate.py'), '--apk', $apk, '--sdk', $sdk, '--expected-certificate', $config.certificateSha256, '--output', (Join-Path $out 'candidate-verification.json'))
    if ($Target -eq 'Lat') { $verifyArguments += '--lat' }
    if ($pilot) { $verifyArguments += '--lat-checkout' }
    & python @verifyArguments
    if ($LASTEXITCODE -ne 0) { throw 'Candidate artifact verification failed; no candidate was delivered.' }
    Copy-Item -LiteralPath $apk -Destination (Join-Path $out $artifactName)
    if ($IncludeLatChecks) {
        Copy-Item -LiteralPath (Join-Path $repo 'app/build/outputs/apk/androidTest/lat/app-lat-androidTest.apk') -Destination (Join-Path $out 'Garmentiva-lat-checks.apk')
    }
    Copy-Item -LiteralPath $config.certificatePath -Destination (Join-Path $out 'candidate-public-certificate.der')
    Write-Output 'Verified local signing candidate created. Product release gates remain open; no store upload occurred.'
} finally {
    foreach ($name in $names) { [Environment]::SetEnvironmentVariable($name, $previous[$name], 'Process') }
    $password = $null
    $secure.Dispose()
    Pop-Location
}
