param([switch]$SkipBuild)
$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot -Parent
$runtime = Join-Path $root '.local'
New-Item -ItemType Directory -Path $runtime -Force | Out-Null
try {
    $current = Invoke-RestMethod 'http://127.0.0.1:8087/api/config' -TimeoutSec 2
    if ($current.demo) {
        Write-Host 'CampusFlow is already running. Open http://127.0.0.1:5173'
        return
    }
} catch { }
foreach ($port in @(8087,54329,5173)) {
    if (Get-NetTCPConnection -State Listen -LocalPort $port -ErrorAction SilentlyContinue) {
        throw "Port $port is occupied. Stop the existing CampusFlow session or choose different local ports."
    }
}
$node = (Get-Command node -ErrorAction Stop).Source
$java = (Get-Command java -ErrorAction Stop).Source
$npmCli = Join-Path (Split-Path $node -Parent) 'node_modules/npm/bin/npm-cli.js'
if (-not (Test-Path -LiteralPath $npmCli)) { throw 'npm CLI not found alongside Node.js. Install Node.js 22 or newer with npm.' }
if (-not (Test-Path (Join-Path $root 'frontend/node_modules'))) {
    Push-Location (Join-Path $root 'frontend')
    try { & $node $npmCli ci; if ($LASTEXITCODE -ne 0) { throw 'Frontend dependency installation failed' } } finally { Pop-Location }
}
if (-not $SkipBuild -or -not (Test-Path (Join-Path $root 'backend/target/dev-classpath.txt'))) {
    Push-Location (Join-Path $root 'backend')
    try {
        & mvn -q test-compile dependency:build-classpath '-Dmdep.outputFile=target/dev-classpath.txt'
        if ($LASTEXITCODE -ne 0) { throw 'Backend compilation failed' }
    } finally { Pop-Location }
}
$redisDir = Join-Path $runtime 'redis/Redis-7.4.7-Windows-x64-msys2'
$redisExe = Join-Path $redisDir 'redis-server.exe'
if (-not (Test-Path -LiteralPath $redisExe)) {
    Write-Host 'Downloading an isolated community Windows Redis build (no service installation).'
    $archive = Join-Path $runtime 'redis.zip'
    Invoke-WebRequest 'https://github.com/redis-windows/redis-windows/releases/download/7.4.7/Redis-7.4.7-Windows-x64-msys2.zip' -OutFile $archive -TimeoutSec 180
    if ((Get-FileHash -LiteralPath $archive -Algorithm SHA256).Hash.ToLowerInvariant() -ne '195be9d6de498825373010a321c4aeac4d88437e31964767ac7fc2dc45c50d75') { throw 'Redis archive checksum mismatch' }
    Expand-Archive -LiteralPath $archive -DestinationPath (Join-Path $runtime 'redis') -Force
}
$records = @()
function Save-ProcessRecord($proc, $kind) {
    $script:records += @{ id=$proc.Id; started=$proc.StartTime.ToUniversalTime().ToString('o'); kind=$kind }
    $script:records | ConvertTo-Json | Set-Content -LiteralPath (Join-Path $runtime 'processes.json') -Encoding utf8
}
if (-not (Get-NetTCPConnection -State Listen -LocalPort 63799 -ErrorAction SilentlyContinue)) {
    $redis = Start-Process -FilePath $redisExe -ArgumentList '--bind 127.0.0.1 --port 63799 --maxmemory 64mb --maxmemory-policy allkeys-lru --appendonly no --save ""' -WorkingDirectory $runtime -WindowStyle Hidden -PassThru -RedirectStandardOutput (Join-Path $runtime 'redis.log') -RedirectStandardError (Join-Path $runtime 'redis-error.log')
    Save-ProcessRecord $redis 'redis'
} else {
    $ping = & (Join-Path $redisDir 'redis-cli.exe') -p 63799 PING
    if ($ping -ne 'PONG') { throw 'Port 63799 is not a working Redis server' }
    Write-Host 'Reusing Redis on port 63799. This script will not stop that existing process.'
}
$classpath = (Join-Path $root 'backend/target/test-classes') + ';' + (Join-Path $root 'backend/target/classes') + ';' + (Get-Content -Raw (Join-Path $root 'backend/target/dev-classpath.txt')).Trim()
$javaArgs = Join-Path $runtime 'java.args'
@('-cp',('"' + $classpath.Replace('\','/') + '"'),'com.campusflow.LocalLauncher') | Set-Content -LiteralPath $javaArgs -Encoding utf8NoBOM
$backend = Start-Process -FilePath $java -ArgumentList ('"@' + $javaArgs + '"') -WorkingDirectory (Join-Path $root 'backend') -WindowStyle Hidden -PassThru -RedirectStandardOutput (Join-Path $runtime 'backend.log') -RedirectStandardError (Join-Path $runtime 'backend-error.log')
Save-ProcessRecord $backend 'backend'
$vite = Join-Path $root 'frontend/node_modules/vite/bin/vite.js'
$frontend = Start-Process -FilePath $node -ArgumentList ('"' + $vite + '" --host 127.0.0.1 --port 5173 --strictPort') -WorkingDirectory (Join-Path $root 'frontend') -WindowStyle Hidden -PassThru -RedirectStandardOutput (Join-Path $runtime 'frontend.log') -RedirectStandardError (Join-Path $runtime 'frontend-error.log')
Save-ProcessRecord $frontend 'frontend'
$deadline = (Get-Date).AddSeconds(120)
do {
    try {
        $health=Invoke-RestMethod 'http://127.0.0.1:8087/actuator/health' -TimeoutSec 2
        $ui=Invoke-WebRequest 'http://127.0.0.1:5173/' -TimeoutSec 2
        if ($health.status -eq 'UP' -and $ui.StatusCode -eq 200) {
            Write-Host 'CampusFlow is ready: http://127.0.0.1:5173'
            Write-Host 'Choose Student, Recruiter, or Officer under Explore the local demo.'
            Write-Host 'Stop with: pwsh -File scripts/Stop-Local.ps1'
            return
        }
    } catch { }
    Start-Sleep -Milliseconds 500
} while ((Get-Date) -lt $deadline)
throw 'Startup timed out. Inspect .local/backend.log and .local/frontend.log; run Stop-Local.ps1 before retrying.'
