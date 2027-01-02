#requires -Version 7.3
param(
    [ValidateNotNullOrEmpty()][ValidateRange(1,18)][int[]]$Chapters = (9..18),
    [ValidateRange(0,237)][int]$SubnetBase = 200,
    [switch]$DockerBuild,
    [string]$ReportRoot = "$PSScriptRoot/../../report"
)
$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $true
$artifact = $null
$image = $null
if (!$DockerBuild -and ($Chapters | Where-Object { $_ -lt 8 })) { throw "CH01～07 请指定 -DockerBuild" }
Push-Location "$PSScriptRoot/.."
try {
    $run = 'iamqa-' + [guid]::NewGuid().ToString('N').Substring(0,10)
    $report = (New-Item -ItemType Directory -Path (Join-Path $ReportRoot $run)).FullName
    Write-Host "报告 $report"
    $catalog = Get-Content chapters/index.json -Raw | ConvertFrom-Json
    node scripts/governance-chapters.mjs
    pnpm run typecheck
    $base = 'chapters/08-enterprise-iam'
    $override = "$report/artifact.yml"
    if ($DockerBuild -and ($Chapters | Where-Object { $_ -ge 8 })) {
        # One shared Dockerfile for CH08–18. Keep the image entrypoint, user and bundled JAR.
        docker build --progress=plain -t "$run-enterprise" $base *> "$report/build.log"
        $image = "$run-enterprise"
        docker image inspect --format '{{.Id}} {{.Config.User}} {{json .Config.Entrypoint}}' $image > "$report/image.log"
        @"
services:
  center: { image: $image }
  erp: { image: $image }
  oa: { image: $image }
"@ | Set-Content $override
    } elseif (!$DockerBuild) {
        mvn -B -ntp -f "$base/pom.xml" package *> "$report/build.log"
        $jar = (Resolve-Path "$base/target/chapter-08-enterprise-iam-*.jar").Path.Replace('\','/')
        $artifact = Join-Path $report 'app.jar'
        Copy-Item -LiteralPath $jar -Destination $artifact
        $jar = $artifact.Replace('\','/')
        # Run the locally tested artifact with the same JRE and uid as the chapter image.
        @"
x-qa: &qa
  image: eclipse-temurin:21-jre-jammy
  user: "10001"
  entrypoint: ["java", "-jar", "/opt/demo/app.jar"]
  volumes:
    - type: bind
      source: '$jar'
      target: /opt/demo/app.jar
      read_only: true
services:
  center: *qa
  erp: *qa
  oa: *qa
"@ | Set-Content $override
    }
    "# Multi-App IAM · $run" | Set-Content "$report/summary.md"
    foreach ($n in $Chapters) {
        $item = $catalog | Where-Object number -eq $n
        $project = "$run-$n"
        $file = if ($item.batchCompose) { $item.batchCompose } else { 'compose.yml' }
        $compose = @('compose','-p',$project,'-f',"chapters/$($item.dir)/$file")
        if ($n -ge 8) { $compose += @('-f',$override) }
        $config = docker @compose config --format json | ConvertFrom-Json
        $ports = $config.services.PSObject.Properties.Value.ports.published
        $busy = [Net.NetworkInformation.IPGlobalProperties]::GetIPGlobalProperties().GetActiveTcpListeners().Port |
            Where-Object { $_ -in $ports }
        if ($busy) { throw "CH$n 端口已占用 $busy" }
        Write-Host "$(Get-Date -Format HH:mm:ss) CH$n $($item.title)"
        $log = "$report/ch$n.log"
        $ok = $false
        $variable = 'IAM_CH{0:D2}_SUBNET' -f $n
        $previous = [Environment]::GetEnvironmentVariable($variable)
        try {
            [Environment]::SetEnvironmentVariable($variable,"10.246.$($SubnetBase+$n).0/24")
            if ($n -lt 8) {
                docker @compose build *> "$report/build-$n.log"
            }
            docker @compose up -d --no-build --wait --wait-timeout 300 *> "$report/start-$n.log"
            & ./scripts/chapters.ps1 test -Chapters $n -WaitForStartup *> "$report/login-$n.log"
            $options = if ($n -in 1,2,8) { '--write-fixtures' }
            node scripts/browser.mjs $n $options *> $log
            if ($n -eq 3) {
                node chapters/03-sso/basic/scripts/check-pages.mjs --write-fixtures *>> $log
            }
            if ($n -ge 9) {
                node scripts/governance-test.mjs $n *>> $log
            }
            Get-Content $log -Tail 2
            $ok = $true
        } catch {
            docker @compose logs --no-color --tail 120 *> "$report/services-$n.log"
            if (Test-Path $log) { Get-Content $log -Tail 16 }
            throw
        } finally {
            # Only this run's random Compose project and its own non-external test volume.
            try { docker @compose down -v --rmi local *> "$report/stop-$n.log" }
            finally { [Environment]::SetEnvironmentVariable($variable,$previous) }
            $status = if ($ok) {'PASS'} else {'FAIL'}
            "- CH$n $($item.title) [$status](ch$n.log)" | Add-Content "$report/summary.md"
        }
    }
} finally {
    Pop-Location
    if ($image) { docker image rm $image *> "$report/remove-image.log" }
    # Keep logs, but release the private copy only after Compose has finished.
    if ($artifact -and (Test-Path -LiteralPath $artifact -PathType Leaf)) {
        Remove-Item -LiteralPath $artifact
    }
}
Write-Host "PASS $report/summary.md"
