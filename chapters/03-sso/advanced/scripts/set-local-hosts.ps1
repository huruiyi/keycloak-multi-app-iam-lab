#Requires -RunAsAdministrator
# Read only the two project aliases. Never replace unrelated hosts entries.
$ErrorActionPreference = 'Stop'
$path = Join-Path $env:SystemRoot 'System32\drivers\etc\hosts'
$lines = Get-Content -LiteralPath $path
$add = @()
foreach ($name in 'appa.tbk.com', 'appb.tbk.com') {
    $entries = @($lines | ForEach-Object {
        $parts = $_.Split('#')[0].Trim() -split '\s+'
        if ($parts -contains $name) { $parts[0] }
    })
    if (@($entries | Where-Object { $_ -ne '127.0.0.1' }).Count) {
        throw "Conflicting hosts entry for $name. Check $path before continuing."
    }
    if (!$entries.Count) { $add += "127.0.0.1 $name" }
}
if ($add.Count) {
    [IO.File]::AppendAllText($path, ("`r`n" + ($add -join "`r`n") + "`r`n"), [Text.Encoding]::ASCII)
}
Get-Content -LiteralPath $path | Select-String 'app[ab]\.tbk\.com'
