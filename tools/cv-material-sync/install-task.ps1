[CmdletBinding()]
param(
    [string]$Config = 'C:\Scripts\cv-price-sync\config.json',
    [string]$Graphics = 'C:\ProgramData\Hexagon\CABINET VISION\Common 2026\Database\Graphics',
    [string]$Mappings = 'C:\Scripts\PGM_Sorting\material_mappings.json',
    [ValidateRange(1, 1440)][int]$IntervalMinutes = 15,
    [switch]$NoBuild
)

$ErrorActionPreference = 'Stop'
$taskName = 'KKC CV Material Sync'
$configPath = (Resolve-Path -LiteralPath $Config).Path
$graphicsPath = (Resolve-Path -LiteralPath $Graphics).Path
$mappingsPath = $ExecutionContext.SessionState.Path.GetUnresolvedProviderPathFromPSPath($Mappings)
$installDir = Join-Path $env:LOCALAPPDATA 'KKC\CV Material Sync'
if (-not $NoBuild) {
    cargo build --release --locked --manifest-path (Join-Path $PSScriptRoot 'Cargo.toml')
    if ($LASTEXITCODE -ne 0) { throw "Material sync build failed ($LASTEXITCODE)" }
}

$built = Join-Path $PSScriptRoot 'target\release\cv-material-sync.exe'
$exe = Join-Path $installDir 'cv-material-sync.exe'
$runner = Join-Path $installDir 'run-sync.ps1'
$cache = Join-Path $installDir 'cache'
New-Item -ItemType Directory -Path $installDir -Force | Out-Null
Copy-Item -LiteralPath $built -Destination $exe -Force
Copy-Item -LiteralPath (Join-Path $PSScriptRoot 'run-sync.ps1') -Destination $runner -Force

$user = [Security.Principal.WindowsIdentity]::GetCurrent().Name
$arguments = '-NoProfile -NonInteractive -ExecutionPolicy Bypass -WindowStyle Hidden -File "{0}" -Config "{1}" -Graphics "{2}" -Cache "{3}" -Mappings "{4}"' -f $runner, $configPath, $graphicsPath, $cache, $mappingsPath
$action = New-ScheduledTaskAction -Execute (Get-Command powershell.exe).Source -Argument $arguments -WorkingDirectory $installDir
$triggers = @(
    (New-ScheduledTaskTrigger -Once -At (Get-Date).AddMinutes(1) -RepetitionInterval (New-TimeSpan -Minutes $IntervalMinutes)),
    (New-ScheduledTaskTrigger -AtLogOn -User $user)
)
$settings = New-ScheduledTaskSettingsSet -MultipleInstances IgnoreNew -StartWhenAvailable `
    -ExecutionTimeLimit (New-TimeSpan -Minutes 30) -AllowStartIfOnBatteries -DontStopIfGoingOnBatteries
$principal = New-ScheduledTaskPrincipal -UserId $user -LogonType Interactive -RunLevel Limited
Register-ScheduledTask -TaskName $taskName -Action $action -Trigger $triggers -Settings $settings `
    -Principal $principal -Description 'Publishes Cabinet Vision texture ZIPs and PGM Sorting material mappings to Ready Jobs.' -Force |
    Select-Object TaskName, State
