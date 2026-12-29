# Output the path for docker compose --env-file. Existing credentials are reused.
[CmdletBinding()]
param([string]$RuntimeDir = $env:SSO_SLO_RUNTIME_DIR)
$ErrorActionPreference = 'Stop'
if (!$RuntimeDir) { $RuntimeDir = Join-Path ([IO.Path]::GetTempPath()) 'iam-ch03-advanced' }
$directory = [IO.Directory]::CreateDirectory($RuntimeDir)
$file = Join-Path $directory.FullName 'chapter.env'
if (!(Test-Path -LiteralPath $file)) {
    $temp = Join-Path $directory.FullName ([guid]::NewGuid().ToString('N'))
    try {
        $lines = @('COMPOSE_PROFILES=basic,advanced') + @(
            foreach ($name in 'POSTGRES_PASSWORD','KEYCLOAK_ADMIN_PASSWORD','APP_A_CLIENT_SECRET','APP_B_CLIENT_SECRET') {
                "$name=$([guid]::NewGuid().ToString('N'))"
            }
        )
        [IO.File]::WriteAllLines($temp, [string[]]$lines)
        try { [IO.File]::Move($temp, $file) }
        catch [IO.IOException] { if (!(Test-Path -LiteralPath $file -PathType Leaf)) { throw } }
    } finally { if (Test-Path -LiteralPath $temp) { [IO.File]::Delete($temp) } }
}
$file
