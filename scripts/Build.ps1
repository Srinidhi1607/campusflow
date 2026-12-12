param([switch]$SkipTests)
$ErrorActionPreference='Stop'
$root=Split-Path $PSScriptRoot -Parent
Push-Location (Join-Path $root 'frontend')
try {
    & node scripts/run.mjs build
    if ($LASTEXITCODE -ne 0) { throw 'React build failed. Install dependencies with npm ci first.' }
} finally { Pop-Location }
Push-Location (Join-Path $root 'backend')
try {
    if ($SkipTests) { & mvn -q package -DskipTests }
    else { & mvn -q verify }
    if ($LASTEXITCODE -ne 0) { throw 'Backend build failed' }
} finally { Pop-Location }
Write-Host 'Built backend/target/campusflow-1.0.0.jar with the React frontend included.'
