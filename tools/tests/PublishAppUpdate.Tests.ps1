param([string]$Publisher = (Join-Path $PSScriptRoot '..\publish_app_update.ps1'))
$ErrorActionPreference = 'Stop'
function Assert-That([bool]$Condition, [string]$Message) { if (-not $Condition) { throw $Message } }
$testRoot = Join-Path ([System.IO.Path]::GetTempPath()) ('kkc-publish-test-' + [guid]::NewGuid())
New-Item -ItemType Directory -Path $testRoot | Out-Null
$feed = Join-Path $testRoot '.appupdates\apps'
$legacy = Join-Path $testRoot '.Updates'
$package = 'com.example.first'
$appDir = Join-Path $feed $package
$otherDir = Join-Path $feed 'com.example.second'
New-Item -ItemType Directory -Path $appDir,$otherDir,$legacy | Out-Null
$source = Join-Path $testRoot 'source.apk'
Set-Content -LiteralPath $source -Value 'new signed artifact fixture'
Set-Content -LiteralPath (Join-Path $appDir 'old.apk') -Value 'old'
Set-Content -LiteralPath (Join-Path $otherDir 'other.apk') -Value 'other'
Set-Content -LiteralPath (Join-Path $legacy 'first-v1.apk') -Value 'old'
Set-Content -LiteralPath (Join-Path $legacy 'second-v1.apk') -Value 'other'
$arguments = @{
    SourceApk=$source; FeedRoot=$feed; PackageName=$package; VersionCode=2; VersionName='1.0.2'
}
try {
    & $Publisher @arguments
    $target = Join-Path $appDir 'com.example.first-v1.0.2-2.apk'
    Assert-That (Test-Path -LiteralPath $target) 'New artifact missing'
    Assert-That (-not (Test-Path -LiteralPath (Join-Path $appDir 'old.apk'))) 'Old canonical APK was retained'
    Assert-That (Test-Path -LiteralPath (Join-Path $legacy 'first-v1.apk')) 'Publishing changed an existing legacy APK'
    Assert-That (Test-Path -LiteralPath (Join-Path $otherDir 'other.apk')) 'Another package was deleted'
    Assert-That (Test-Path -LiteralPath (Join-Path $legacy 'second-v1.apk')) 'Another legacy package was deleted'
    Assert-That (@(Get-ChildItem -LiteralPath $legacy -File).Count -eq 2) 'Canonical publishing wrote to the legacy folder'
    $manifest = Get-Content -LiteralPath (Join-Path $feed 'manifest.json') -Raw | ConvertFrom-Json
    $entry = @($manifest.apps | Where-Object packageName -eq $package)[0]
    Assert-That ($entry.versionCode -eq 2) 'Manifest version mismatch'
    Assert-That ($entry.sha256 -eq (Get-FileHash -LiteralPath $target -Algorithm SHA256).Hash.ToLowerInvariant()) 'Manifest hash mismatch'
    # The first publish ran on an empty feed (no manifest.json yet): default General gives floor 0.
    Assert-That (@($manifest.apps).Count -eq 1) 'First publish must start from an empty manifest'
    Assert-That ([long]$entry.minRequiredVersionCode -eq 0) 'First General publish on an empty manifest must give minRequiredVersionCode 0'
    Assert-That ($entry.update -eq 'General') 'First publish must default to update=General'

    # Missing sources and rejected downgrades must preserve the published version.
    $arguments.SourceApk = Join-Path $testRoot 'missing.apk'
    $failed = $false
    try { & $Publisher @arguments } catch { $failed = $true }
    Assert-That $failed 'Missing source was accepted'
    Assert-That (Test-Path -LiteralPath $target) 'Missing source deleted current version'
    $arguments.SourceApk = $source
    $arguments.VersionCode = 1
    $failed = $false
    try { & $Publisher @arguments } catch { $failed = $true }
    Assert-That $failed 'Downgrade was accepted'
    Assert-That (Test-Path -LiteralPath $target) 'Downgrade deleted current version'

    # A release can supersede the current artifact without touching legacy output.
    $arguments.VersionCode = 3
    $arguments.VersionName = '1.0.3'
    & $Publisher @arguments
    Assert-That (-not (Test-Path -LiteralPath $target)) 'Superseded release still exists'
    $manifest = Get-Content -LiteralPath (Join-Path $feed 'manifest.json') -Raw | ConvertFrom-Json
    Assert-That (@($manifest.history | Where-Object packageName -eq $package).Count -eq 0) 'History points at deleted APKs'

    # General/Emergency flag: General carries the previous floor forward, Emergency raises it to the new version.
    $entry = @($manifest.apps | Where-Object packageName -eq $package)[0]
    Assert-That ($entry.minRequiredVersionCode -eq 0) 'A General publish after a General publish must keep minRequiredVersionCode at 0'
    Assert-That ($entry.update -eq 'General') 'General publish must mark the entry update=General'
    $arguments.VersionCode = 4
    $arguments.VersionName = '1.0.4'
    & $Publisher @arguments -Update Emergency
    $manifest = Get-Content -LiteralPath (Join-Path $feed 'manifest.json') -Raw | ConvertFrom-Json
    $entry = @($manifest.apps | Where-Object packageName -eq $package)[0]
    Assert-That ($entry.minRequiredVersionCode -eq 4) 'Emergency publish must set minRequiredVersionCode to its versionCode'
    Assert-That ($entry.update -eq 'Emergency') 'Emergency publish must mark the entry update=Emergency'
    $arguments.VersionCode = 5
    $arguments.VersionName = '1.0.5'
    & $Publisher @arguments -Update General
    $manifest = Get-Content -LiteralPath (Join-Path $feed 'manifest.json') -Raw | ConvertFrom-Json
    $entry = @($manifest.apps | Where-Object packageName -eq $package)[0]
    Assert-That ($entry.versionCode -eq 5) 'General publish after Emergency did not publish v5'
    Assert-That ($entry.minRequiredVersionCode -eq 4) 'General publish must carry the previous minRequiredVersionCode forward'
    $arguments.VersionCode = 6
    $arguments.VersionName = '1.0.6'
    $failed = $false
    try { & $Publisher @arguments -Update Bogus } catch { $failed = $true }
    Assert-That $failed 'Invalid -Update value was accepted'
    $manifest = Get-Content -LiteralPath (Join-Path $feed 'manifest.json') -Raw | ConvertFrom-Json
    Assert-That (@($manifest.apps | Where-Object packageName -eq $package)[0].versionCode -eq 5) 'Rejected -Update value changed the manifest'

    # Legacy entries (old publisher, no update marker, minRequiredVersionCode == versionCode) must not carry their floor.
    $legacyPackage = 'com.example.legacy'
    $manifest.apps = @($manifest.apps) + @([pscustomobject]@{
        packageName=$legacyPackage; versionCode=7; versionName='1.0.7'; apkFile='legacy-7.apk'; sha256='00'
        minRequiredVersionCode=7; rolloutChannel='stable'; publishedAt='2026-11-01T00:00:00Z'; allowDowngrade=$false
    })
    $manifest | ConvertTo-Json -Depth 100 | Set-Content -LiteralPath (Join-Path $feed 'manifest.json') -Encoding UTF8
    & $Publisher -SourceApk $source -FeedRoot $feed -PackageName $legacyPackage -VersionCode 8 -VersionName '1.0.8'
    $manifest = Get-Content -LiteralPath (Join-Path $feed 'manifest.json') -Raw | ConvertFrom-Json
    $entry = @($manifest.apps | Where-Object packageName -eq $legacyPackage)[0]
    Assert-That ($entry.versionCode -eq 8) 'General publish over a legacy entry did not publish v8'
    Assert-That ($entry.minRequiredVersionCode -eq 0) 'General publish must ignore a legacy (unmarked) entry floor'
    Assert-That ($entry.update -eq 'General') 'General publish over a legacy entry must add update=General'
    Assert-That (@($manifest.apps | Where-Object packageName -eq $package)[0].minRequiredVersionCode -eq 4) 'Publishing another package changed this floor'

    # Older legacy entries may lack the minRequiredVersionCode property entirely; General still gives floor 0.
    $barePackage = 'com.example.bare'
    $manifest.apps = @($manifest.apps) + @([pscustomobject]@{
        packageName=$barePackage; versionCode=9; versionName='1.0.9'; apkFile='bare-9.apk'; sha256='00'
        rolloutChannel='stable'; publishedAt='2026-11-01T00:00:00Z'; allowDowngrade=$false
    })
    $manifest | ConvertTo-Json -Depth 100 | Set-Content -LiteralPath (Join-Path $feed 'manifest.json') -Encoding UTF8
    & $Publisher -SourceApk $source -FeedRoot $feed -PackageName $barePackage -VersionCode 10 -VersionName '1.0.10'
    $manifest = Get-Content -LiteralPath (Join-Path $feed 'manifest.json') -Raw | ConvertFrom-Json
    $entry = @($manifest.apps | Where-Object packageName -eq $barePackage)[0]
    Assert-That ($entry.versionCode -eq 10) 'General publish over an entry without minRequiredVersionCode did not publish v10'
    Assert-That ($null -ne $entry.PSObject.Properties['minRequiredVersionCode']) 'General publish must write minRequiredVersionCode'
    Assert-That ([long]$entry.minRequiredVersionCode -eq 0) 'General publish over an entry without minRequiredVersionCode must give floor 0'
    Assert-That ($entry.update -eq 'General') 'General publish over an entry without minRequiredVersionCode must add update=General'

    # The publisher no longer accepts bridge-output parameters.
    $bridgeArguments = @{
        SourceApk=$source; FeedRoot=$feed; PackageName='com.example.bridge'
        VersionCode=1; VersionName='1.0.0'; LegacyDirectory=$legacy
        LegacyFileName='bridge-v1.apk'; LegacyPattern='bridge-v*.apk'
    }
    $failed = $false
    try { & $Publisher @bridgeArguments } catch { $failed = $true }
    Assert-That $failed 'Publisher still accepts legacy bridge output parameters'
    Assert-That (-not (Test-Path -LiteralPath (Join-Path $legacy 'bridge-v1.apk'))) 'Rejected bridge output created an APK'
    Write-Output 'PASS: canonical publication, hashes, package-scoped cleanup, source failure, downgrade, legacy preservation, bridge rejection, manifest history'
} finally {
    $resolvedTestRoot = [System.IO.Path]::GetFullPath($testRoot)
    $tempRoot = [System.IO.Path]::GetFullPath([System.IO.Path]::GetTempPath())
    if (-not $resolvedTestRoot.StartsWith($tempRoot, [StringComparison]::OrdinalIgnoreCase)) { throw 'Unsafe test cleanup path' }
    Remove-Item -LiteralPath $resolvedTestRoot -Recurse -Force
}

