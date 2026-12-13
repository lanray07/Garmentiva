[CmdletBinding()]
param([string]$RecoveryDirectory='')
$ErrorActionPreference='Stop'
$repo=[IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..'))
$compiler=Join-Path $env:WINDIR 'Microsoft.NET/Framework64/v4.0.30319/csc.exe'
if(-not(Test-Path -LiteralPath $compiler)) {throw 'The existing free Windows .NET Framework compiler is required.'}
$folder=Join-Path $repo 'app/build/recovery-tools'
$null=New-Item -ItemType Directory -Path $folder -Force
$exe=Join-Path $folder 'GarmentivaRecovery.exe'
& $compiler /nologo /target:winexe /codepage:65001 "/out:$exe" /reference:System.Windows.Forms.dll /reference:System.Drawing.dll /reference:System.Security.dll /reference:System.Web.Extensions.dll (Join-Path $repo 'tools/RecoverySetup.cs')
if($LASTEXITCODE -ne 0) {throw 'Recovery window compilation failed.'}
$config=@{workspace=$repo;python=(Get-Command python.exe).Source;sdk=(Join-Path $env:LOCALAPPDATA 'Android/Sdk');java_home=$env:JAVA_HOME}
if($RecoveryDirectory) {$config.resume_directory=[IO.Path]::GetFullPath($RecoveryDirectory)}
$config | ConvertTo-Json | Set-Content -LiteralPath (Join-Path $folder 'launcher-config.json') -Encoding utf8
$fixture=Join-Path $folder 'synthetic-dpapi.private.txt'
$synthetic=ConvertTo-SecureString 'Synthetic recovery setup check' -AsPlainText -Force
try {$synthetic | ConvertFrom-SecureString | Set-Content -LiteralPath $fixture -Encoding utf8} finally {$synthetic.Dispose()}
$test=Start-Process -FilePath $exe -ArgumentList @('--self-test',"`"$fixture`"") -WindowStyle Hidden -PassThru -Wait
if($test.ExitCode -ne 0) {throw 'Recovery helper DPAPI compatibility self-test failed.'}
Write-Output 'Local recovery window built; synthetic DPAPI compatibility check passed. No real key or personal data read.'
