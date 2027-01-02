#requires -Version 7.0
$ErrorActionPreference = 'Stop'
Push-Location (Split-Path $PSScriptRoot -Parent)
try {
    function Invoke-ProjectCheck {
        param([string]$Tool, [Parameter(ValueFromRemainingArguments)][string[]]$Arguments)
        & $Tool @Arguments
        if ($LASTEXITCODE -ne 0) { throw "检查失败 $Tool $Arguments" }
    }
    Invoke-ProjectCheck node scripts/check-conventions.mjs
    Invoke-ProjectCheck node scripts/governance-chapters.mjs
    $projects = @('.')
    if (!$projects.Count) { throw '未发现前端项目' }
    foreach ($project in $projects) {
        Push-Location $project
        try {
            Write-Host (Get-Location)
            $tasks = (Get-Content package.json -Raw | ConvertFrom-Json).scripts
            foreach ($task in @('lint', 'format:check', 'typecheck', 'test', 'test:session', 'build')) {
                if ($tasks.$task -and ($task -ne 'test' -or !$tasks.'test:session')) {
                    Invoke-ProjectCheck pnpm run $task
                }
            }
        } finally { Pop-Location }
    }
    Invoke-ProjectCheck git diff '--check'
    Invoke-ProjectCheck git diff '--cached' '--check'
} finally { Pop-Location }
