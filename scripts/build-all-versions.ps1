param([switch]$UsePinnedPack)
$ErrorActionPreference = 'Stop'
Push-Location (Split-Path -Parent $PSScriptRoot)
try {
    $options = @()
    if ($UsePinnedPack) {
        python scripts/fetch-pack.py
        if ($LASTEXITCODE) { throw 'Dependency download failed' }
        $options += '-PpackMods=build/pack-mods'
    }
    & .\gradlew.bat distMod @options
    if ($LASTEXITCODE) { throw 'Build failed' }
} finally { Pop-Location }
