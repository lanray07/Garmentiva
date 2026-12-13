[CmdletBinding()]
param()
$ErrorActionPreference='Stop'
& (Join-Path $PSScriptRoot 'Build-RecoverySetup.ps1')
$repo=[IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..'))
# This is an interactive owner-operated passphrase window, not a background helper.
Start-Process -FilePath (Join-Path $repo 'app/build/recovery-tools/GarmentivaRecovery.exe') -WindowStyle Normal
