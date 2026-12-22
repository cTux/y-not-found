param([switch]$Deploy, [switch]$DryRun, [switch]$ProductionOnly)
$ErrorActionPreference = 'Stop'
$options = @()
if ($Deploy) { $options += '--deploy' }
if ($DryRun) { $options += '--dry-run' }
if ($ProductionOnly) { $options += '--production-only' }
python "$PSScriptRoot/release.py" @options
exit $LASTEXITCODE
