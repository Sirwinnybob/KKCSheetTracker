param(
    [Parameter(Mandatory)][string]$Config,
    [Parameter(Mandatory)][string]$Graphics,
    [Parameter(Mandatory)][string]$Cache,
    [Parameter(Mandatory)][string]$Mappings
)

$log = Join-Path $PSScriptRoot 'sync.log'
if ((Test-Path -LiteralPath $log) -and (Get-Item -LiteralPath $log).Length -gt 1MB) {
    Move-Item -LiteralPath $log -Destination (Join-Path $PSScriptRoot 'sync.previous.log') -Force
}
Add-Content -LiteralPath $log -Value "[$(Get-Date -Format o)] CV material sync started"
& (Join-Path $PSScriptRoot 'cv-material-sync.exe') $Config $Graphics $Cache --mappings $Mappings 2>&1 |
    Add-Content -LiteralPath $log
$exitCode = $LASTEXITCODE
Add-Content -LiteralPath $log -Value "[$(Get-Date -Format o)] Exit $exitCode"
exit $exitCode
