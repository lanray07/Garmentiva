[CmdletBinding()]
param(
    [string]$KeyDirectory = (Join-Path ([Environment]::GetFolderPath('UserProfile')) '.codex/signing/garmentiva-candidate')
)
$ErrorActionPreference = 'Stop'
if (-not $IsWindows) { throw 'This local credential workflow requires Windows DPAPI.' }
if (-not $env:JAVA_HOME) { throw 'Set JAVA_HOME to JDK 17 first.' }
$repo = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..'))
$keyRoot = [IO.Path]::GetFullPath($KeyDirectory)
if ($keyRoot.Equals($repo, [StringComparison]::OrdinalIgnoreCase) -or $keyRoot.StartsWith($repo + [IO.Path]::DirectorySeparatorChar, [StringComparison]::OrdinalIgnoreCase)) {
    throw 'Signing credentials must be outside the checkout.'
}
if ((Test-Path -LiteralPath $keyRoot) -and (Get-ChildItem -LiteralPath $keyRoot -Force | Select-Object -First 1)) {
    throw 'Candidate directory is not empty. Existing key material will not be replaced.'
}
$null = New-Item -ItemType Directory -Path $keyRoot -Force
$owner = [Security.Principal.WindowsIdentity]::GetCurrent().User
$acl = [Security.AccessControl.DirectorySecurity]::new()
$acl.SetOwner($owner)
$acl.SetAccessRuleProtection($true, $false)
foreach ($sid in @($owner, [Security.Principal.SecurityIdentifier]::new('S-1-5-18'))) {
    $acl.AddAccessRule([Security.AccessControl.FileSystemAccessRule]::new($sid, 'FullControl', 'ContainerInherit, ObjectInherit', 'None', 'Allow'))
}
Set-Acl -LiteralPath $keyRoot -AclObject $acl
$password = [Convert]::ToBase64String([Security.Cryptography.RandomNumberGenerator]::GetBytes(48))
$secure = ConvertTo-SecureString $password -AsPlainText -Force
$configPath = Join-Path $keyRoot 'signing.local.json'
$keyPath = Join-Path $keyRoot 'garmentiva-candidate.p12'
$certPath = Join-Path $keyRoot 'garmentiva-candidate-cert.der'
$config = [ordered]@{
    schema = 1; applicationId = 'com.garmentiva.app'; purpose = 'LOCAL_CANDIDATE_NOT_REGISTERED_WITH_ANY_STORE'
    alias = 'garmentiva-candidate'; keystorePath = $keyPath; certificatePath = $certPath
    passwordDpapi = ConvertFrom-SecureString $secure; state = 'creating'; certificateSha256 = $null
}
# Persist encrypted recovery information before generating the key. No clear password is written.
$config | ConvertTo-Json | Set-Content -LiteralPath $configPath -Encoding utf8
$previous = [Environment]::GetEnvironmentVariable('GARMENTIVA_CANDIDATE_PASSWORD', 'Process')
try {
    [Environment]::SetEnvironmentVariable('GARMENTIVA_CANDIDATE_PASSWORD', $password, 'Process')
    & (Join-Path $env:JAVA_HOME 'bin/keytool.exe') -genkeypair -noprompt -storetype PKCS12 -keystore $keyPath -alias $config.alias -keyalg RSA -keysize 3072 -sigalg SHA256withRSA -validity 10000 -dname 'CN=Garmentiva Local Signing Candidate, OU=Garmentiva' -storepass:env GARMENTIVA_CANDIDATE_PASSWORD -keypass:env GARMENTIVA_CANDIDATE_PASSWORD
    if ($LASTEXITCODE -ne 0) { throw 'Candidate key generation failed. Existing partial files are retained for recovery.' }
    & (Join-Path $env:JAVA_HOME 'bin/keytool.exe') -exportcert -keystore $keyPath -alias $config.alias -storepass:env GARMENTIVA_CANDIDATE_PASSWORD -file $certPath
    if ($LASTEXITCODE -ne 0) { throw 'Certificate export failed. Candidate files are retained.' }
    $config.certificateSha256 = (Get-FileHash -LiteralPath $certPath -Algorithm SHA256).Hash.ToLowerInvariant()
    $config.state = 'ready'
    $config | ConvertTo-Json | Set-Content -LiteralPath $configPath -Encoding utf8
    [pscustomobject]@{ConfigPath = $configPath; CertificateSha256 = $config.certificateSha256; RegisteredWithStore = $false} | ConvertTo-Json
} finally {
    [Environment]::SetEnvironmentVariable('GARMENTIVA_CANDIDATE_PASSWORD', $previous, 'Process')
    $password = $null
    $secure.Dispose()
}
