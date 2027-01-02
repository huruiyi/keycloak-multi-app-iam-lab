#Requires -Version 5.1
param(
    [Parameter(Mandatory, Position = 0)]
    [ValidateSet('up', 'test', 'down')]
    [string] $Action,
    [int[]] $Chapters,
    [switch] $WaitForStartup
)

$ErrorActionPreference = 'Stop'
$repositoryRoot = Split-Path -Parent $PSScriptRoot
$catalog = Get-Content -LiteralPath (Join-Path $repositoryRoot 'chapters/index.json') -Raw -Encoding UTF8 | ConvertFrom-Json
$files = foreach ($item in $catalog) {
    if ($item.dir -notmatch '^[0-9]{2}-[a-z0-9-]+$') { throw "Invalid chapter: $($item.dir)" }
    Get-Item -LiteralPath (Join-Path $repositoryRoot "chapters/$($item.dir)/compose.yml")
}
$discovered = @(Get-ChildItem -Path (Join-Path $repositoryRoot 'chapters/*/compose.yml') -File)
if (Compare-Object @($discovered.FullName) @($files.FullName)) { throw 'Update chapters/index.json to match the chapter directories.' }
if (!$files) { throw 'No chapter compose.yml files found.' }

# Check the resolved Compose configuration before starting any projects.
$owners = @{}
function Register-ChapterResource([string] $Key, [string] $Owner) {
    if ($owners.ContainsKey($Key)) {
        throw "Duplicate $Key in $($owners[$Key]) and $Owner"
    }
    $owners[$Key] = $Owner
}

function Get-ChapterConfig([string] $ComposeFile) {
    # Compose emits UTF-8. Decode the pipe independently of the Windows console code page.
    $process = [System.Diagnostics.Process]::new()
    try {
        $process.StartInfo.FileName = 'docker'
        $process.StartInfo.Arguments = 'compose -f "{0}" config --format json' -f $ComposeFile
        $process.StartInfo.UseShellExecute = $false
        $process.StartInfo.CreateNoWindow = $true
        $process.StartInfo.RedirectStandardOutput = $true
        $process.StartInfo.StandardOutputEncoding = [Text.Encoding]::UTF8
        $null = $process.Start()
        $json = $process.StandardOutput.ReadToEnd()
        $process.WaitForExit()
        if ($process.ExitCode -ne 0) { throw "Invalid Compose configuration in $ComposeFile" }
        ConvertFrom-Json -InputObject $json
    } finally {
        $process.Dispose()
    }
}

if ($Chapters) {
    foreach ($id in $Chapters) {
        if ($id -notin $catalog.number) { throw "Unknown chapter $id" }
    }
    $files = $files | Where-Object { [int]$_.Directory.Name.Split('-')[0] -in $Chapters }
}
$definitions = foreach ($file in $files) {
    $chapter = $catalog | Where-Object dir -eq $file.Directory.Name
    $composeFile = if ($chapter.batchCompose) {
        Join-Path $file.DirectoryName $chapter.batchCompose
    } else { $file.FullName }
    $config = Get-ChapterConfig $composeFile
    $name = $config.name
    Register-ChapterResource "project $name" $file.Directory.Name
    if ($Action -eq 'down') {
        [pscustomobject]@{ Name = $name; File = $composeFile }
        continue
    }
    Register-ChapterResource "network $($config.networks.default.name)" $name
    Register-ChapterResource "volume $($config.volumes.'postgres-data'.name)" $name
    $apps = foreach ($entry in $config.services.PSObject.Properties) {
        $service = $entry.Value
        $owner = "$name/$($entry.Name)"
        foreach ($port in $service.ports) {
            Register-ChapterResource "host port $($port.published)" $owner
        }
        $envConfig = $service.environment
        if ($envConfig.KC_HTTP_RELATIVE_PATH) {
            Register-ChapterResource "Keycloak path $($envConfig.KC_HTTP_RELATIVE_PATH)" $owner
        }
        if ($envConfig.DEMO_APP_CODE) {
            Register-ChapterResource "session cookie $($envConfig.DEMO_SESSION_COOKIE)" $owner
            $url = if ($service.ports) { "http://localhost:$($service.ports[0].published)" } else { $envConfig.DEMO_PUBLIC_URL }
            $login = "$url/login"
            if ($envConfig.DEMO_ISSUER) {
                $login = "$($envConfig.DEMO_ISSUER)/protocol/openid-connect/auth"
            }
            [pscustomobject]@{ Url = $url; Login = $login; Cookie = $envConfig.DEMO_SESSION_COOKIE }
        }
    }
    if (!$apps) { throw "No application endpoints configured for $name" }
    [pscustomobject]@{ Name = $name; File = $composeFile; Apps = @($apps) }
}

$runChapter = {
    param($Chapter, $Action, $WaitForStartup)
    $name = $Chapter.Name
    if ($Action -ne 'test') {
        $options = @('down')
        if ($Action -eq 'up') {
            $options = @('up', '--build', '--detach', '--wait')
        }
        # Windows PowerShell also routes Docker's progress messages through stderr.
        $log = docker compose --progress quiet -p $name -f $Chapter.File @options 2>&1
        if ($LASTEXITCODE -ne 0) { throw "$name $Action failed. $($log -join [Environment]::NewLine)" }
        if ($Action -eq 'down') { return "$name stopped" }
    }

    # Spring Boot can still be starting after Compose reports a running container.
    $ErrorActionPreference = 'Stop'
    Add-Type -AssemblyName System.Net.Http
    $handler = [System.Net.Http.HttpClientHandler]::new()
    $handler.UseProxy = $false
    $client = [System.Net.Http.HttpClient]::new($handler)
    $client.Timeout = [TimeSpan]::FromSeconds(10)
    $deadline = [DateTime]::UtcNow.AddSeconds(150)
    try {
        foreach ($app in $Chapter.Apps) {
            while ($true) {
                try {
                    $response = $client.GetAsync($app.Url).GetAwaiter().GetResult()
                    break
                } catch {
                    if (($Action -eq 'test' -and !$WaitForStartup) -or [DateTime]::UtcNow -ge $deadline) {
                        throw "$name $($app.Url) failed to connect. $($_.Exception.Message)"
                    }
                    Start-Sleep -Seconds 2
                }
            }
            $login = $response.RequestMessage.RequestUri.GetLeftPart([System.UriPartial]::Path)
            $status = [int] $response.StatusCode
            $response.Dispose()
            if ($status -ne 200 -or $login -ne $app.Login) {
                throw "$name $($app.Url) expected $($app.Login), received HTTP $status at $login"
            }
            if (!$handler.CookieContainer.GetCookies([uri]$app.Url)[$app.Cookie]) {
                throw "$name $($app.Url) missing cookie $($app.Cookie)"
            }
            "$name OK $($app.Url) -> $login"
        }
    } finally {
        $client.Dispose()
    }
}

Write-Host "Docker Compose $Action - $($definitions.Count) independent chapters"
$jobs = foreach ($chapter in $definitions) {
    Start-Job -Name $chapter.Name -ScriptBlock $runChapter -ArgumentList $chapter, $Action, $WaitForStartup.IsPresent
}
Receive-Job -Job $jobs -Wait -ErrorAction Continue
$failed = $jobs | Where-Object State -ne 'Completed'
Remove-Job -Job $jobs
if ($failed) { throw "Failed chapters: $($failed.Name -join ', ')" }
