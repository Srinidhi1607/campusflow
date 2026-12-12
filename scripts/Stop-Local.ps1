$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot -Parent
$runtime = Join-Path $root '.local'
$recordPath = Join-Path $runtime 'processes.json'
if (-not (Test-Path -LiteralPath $recordPath)) { Write-Host 'No script-managed local session found.'; return }
$records = @(Get-Content -Raw -LiteralPath $recordPath | ConvertFrom-Json)
foreach ($record in $records) {
    $proc = Get-Process -Id $record.id -ErrorAction SilentlyContinue
    if (-not $proc) { continue }
    if ($proc.StartTime.ToUniversalTime().Ticks -ne ([datetime]$record.started).ToUniversalTime().Ticks) { Write-Warning "Skipping reused process ID $($record.id)"; continue }
    if ($record.kind -eq 'backend') {
        New-Item -ItemType File -Path (Join-Path $runtime 'stop-backend') -Force | Out-Null
        try { Wait-Process -Id $proc.Id -Timeout 30 -ErrorAction Stop } catch { Write-Warning 'Backend did not stop yet. Inspect its log; no process was forcibly terminated.' }
    } elseif ($record.kind -eq 'redis') {
        & (Join-Path $runtime 'redis/Redis-7.4.7-Windows-x64-msys2/redis-cli.exe') -p 63799 SHUTDOWN NOSAVE
    } elseif ($record.kind -eq 'frontend') {
        Stop-Process -Id $proc.Id
    }
}
Write-Host 'Stopped the managed session. PostgreSQL data remains in .local/postgres-data.'
