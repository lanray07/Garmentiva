[CmdletBinding()]
param([Parameter(Mandatory=$true)][string]$RecoveryDirectory,[Parameter(Mandatory=$true)][ValidatePattern('^[A-Za-z0-9]{8,64}$')][string]$DeviceSerial,[switch]$AllowAbsentOriginal)
$ErrorActionPreference='Stop'
$repo=[IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..'))
$folder=Join-Path $repo 'app/build/recovery-tools'
$compiler=Join-Path $env:WINDIR 'Microsoft.NET/Framework64/v4.0.30319/csc.exe'
$exe=Join-Path $folder 'GarmentivaOriginalRecovery.exe'
& $compiler /nologo /target:winexe /codepage:65001 "/out:$exe" /reference:System.Windows.Forms.dll /reference:System.Drawing.dll /reference:System.Web.Extensions.dll (Join-Path $repo 'tools/OriginalRecovery.cs')
if($LASTEXITCODE -ne 0){throw 'Original recovery window compilation failed.'}
@{workspace=$repo;python=(Get-Command python.exe).Source;recovery_directory=[IO.Path]::GetFullPath($RecoveryDirectory);device_serial=$DeviceSerial;allow_absent_original=$AllowAbsentOriginal.IsPresent} | ConvertTo-Json | Set-Content -LiteralPath (Join-Path $folder 'original-recovery-config.json') -Encoding utf8
Write-Output 'Owner-operated original recovery window built. No device or personal data changed.'
