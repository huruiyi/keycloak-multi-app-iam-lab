#Requires -Version 5.1
param([Parameter(Mandatory)][ValidateSet('A', 'B')][string]$App)
$ErrorActionPreference = 'Stop'
$port = if ($App -eq 'A') { 10000 } else { 20000 }
$mainClass = "com.example.app$($App.ToLowerInvariant()).App$($App.ToUpperInvariant())Application"
$listeners = Get-NetTCPConnection -State Listen | Where-Object LocalPort -eq $port
foreach ($processId in @($listeners | Select-Object -ExpandProperty OwningProcess -Unique)) {
    $process = Get-Process -Id $processId -ErrorAction SilentlyContinue
    if (!$process) { continue }
    try {
        if ($process.ProcessName -notin 'java', 'javaw') {
            throw "Port $port belongs to $($process.ProcessName) (PID $processId). Leaving it running."
        }
        # Hold the process handle while checking the JVM to avoid PID reuse.
        $null = $process.Handle
        $jps = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME 'bin/jps.exe' } else { 'jps.exe' }
        $jvms = & $jps -l
        if ($LASTEXITCODE -ne 0 -or "$processId $mainClass" -cnotin $jvms) {
            throw "Could not confirm that PID $processId runs $mainClass. Leaving it running."
        }
        $process.Kill()
        if (!$process.WaitForExit(10000)) { throw "Timed out stopping App $App (PID $processId)." }
        Write-Host "Stopped App $App (PID $processId)."
    } finally { $process.Dispose() }
}
