param([switch]$Deploy, [switch]$DryRun)
$ErrorActionPreference = 'Stop'
$options = @()
if ($Deploy) { $options += '--deploy' }
if ($DryRun) { $options += '--dry-run' }
python "$PSScriptRoot/release.py" @options
exit $LASTEXITCODE
